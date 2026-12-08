package dz.revisia.quiz.service;

import dz.revisia.proto.AiServiceGrpc;
import dz.revisia.proto.CourseServiceGrpc;
import dz.revisia.proto.CourseText;
import dz.revisia.proto.GenerateQuizRequest;
import dz.revisia.proto.GeneratedQuestion;
import dz.revisia.proto.GeneratedQuiz;
import dz.revisia.proto.GetCourseTextRequest;
import dz.revisia.quiz.entity.Choice;
import dz.revisia.quiz.entity.Question;
import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.entity.QuizStatus;
import dz.revisia.quiz.notification.NotificationService;
import dz.revisia.quiz.notification.QuizNotification;
import dz.revisia.quiz.repository.QuizRepository;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Generates a quiz in the BACKGROUND: course text (gRPC to course-service) -> quiz (gRPC to ai-service)
 * -> saved as DRAFT, or FAILED with the reason. The teacher is notified by SSE at the end.
 */
@Service
public class QuizGenerationService {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);
    private static final int MAX_ERROR_LENGTH = 500; // size of the error_message column

    private final QuizRepository quizRepository;
    private final CourseServiceGrpc.CourseServiceBlockingStub courseStub;
    private final AiServiceGrpc.AiServiceBlockingStub aiStub;
    private final NotificationService notificationService;
    private final TransactionTemplate transaction;
    private final Duration courseTimeout;
    private final Duration aiTimeout;

    public QuizGenerationService(QuizRepository quizRepository,
                                 CourseServiceGrpc.CourseServiceBlockingStub courseStub,
                                 AiServiceGrpc.AiServiceBlockingStub aiStub,
                                 NotificationService notificationService,
                                 TransactionTemplate transaction,
                                 @Value("${quiz.grpc.course-timeout}") Duration courseTimeout,
                                 @Value("${quiz.grpc.ai-timeout}") Duration aiTimeout) {
        this.quizRepository = quizRepository;
        this.courseStub = courseStub;
        this.aiStub = aiStub;
        this.notificationService = notificationService;
        this.transaction = transaction;
        this.courseTimeout = courseTimeout;
        this.aiTimeout = aiTimeout;
    }

    /**
     * @Async: the caller gets control back at once; this method runs on a thread of "quizGenerationExecutor".
     * It must be called from ANOTHER bean (the call goes through Spring's proxy, which is what starts the thread).
     */
    @Async("quizGenerationExecutor")
    public void generate(Long quizId) {
        Quiz quiz = quizRepository.findById(quizId).orElse(null);
        if (quiz == null) {
            return;
        }
        log.info("Quiz {}: generation started (course {}, {} questions)", quizId, quiz.getCourseId(), quiz.getQuestionCount());
        try {
            CourseText course = courseStub.withDeadlineAfter(courseTimeout.toMillis(), TimeUnit.MILLISECONDS)
                    .getCourseText(GetCourseTextRequest.newBuilder().setCourseId(quiz.getCourseId()).build());
            if (course.getTeacherId() != quiz.getTeacherId()) {
                // a teacher can only generate a quiz from THEIR course (the text would leak into the quiz otherwise)
                throw new IllegalStateException("This course does not belong to you");
            }

            GeneratedQuiz generated = aiStub.withDeadlineAfter(aiTimeout.toMillis(), TimeUnit.MILLISECONDS)
                    .generateQuiz(GenerateQuizRequest.newBuilder()
                            .setCourseTitle(course.getTitle())
                            .setCourseText(course.getText())
                            .setDifficulty(dz.revisia.proto.Difficulty.valueOf(quiz.getDifficulty().name()))
                            .setQuestionCount(quiz.getQuestionCount())
                            .build());
            if (generated.getQuestionsCount() == 0) {
                throw new IllegalStateException("The AI returned no question");
            }

            saveDraft(quizId, generated);
            log.info("Quiz {}: DRAFT ready ({} questions)", quizId, generated.getQuestionsCount());
            notificationService.send(quiz.getTeacherId(), new QuizNotification(quizId, QuizStatus.DRAFT));
        } catch (Exception e) {
            log.warn("Quiz {}: generation failed: {}", quizId, e.toString());
            markFailed(quizId, describe(e));
            notificationService.send(quiz.getTeacherId(), new QuizNotification(quizId, QuizStatus.FAILED));
        }
    }

    /** A restart kills the background threads: a quiz still GENERATING would stay stuck for ever. */
    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedGenerations() {
        List<Quiz> stuck = quizRepository.findByStatus(QuizStatus.GENERATING);
        stuck.forEach(q -> markFailed(q.getId(), "Generation interrupted by a restart of the service"));
        if (!stuck.isEmpty()) {
            log.warn("{} quiz(zes) left in GENERATING were marked FAILED", stuck.size());
        }
    }

    private void saveDraft(Long quizId, GeneratedQuiz generated) {
        transaction.executeWithoutResult(status -> {
            Quiz quiz = quizRepository.findById(quizId).orElseThrow();
            quiz.setTitle(generated.getTitle());
            int position = 1;
            for (GeneratedQuestion g : generated.getQuestionsList()) {
                Question question = new Question(position++, g.getText(), g.getExplanation());
                int choicePosition = 1;
                for (var c : g.getChoicesList()) {
                    question.addChoice(new Choice(choicePosition++, c.getText(), c.getCorrect()));
                }
                quiz.addQuestion(question);
            }
            quiz.setStatus(QuizStatus.DRAFT); // the AI has proposed: now it is the teacher's turn
            quizRepository.save(quiz);
        });
    }

    private void markFailed(Long quizId, String reason) {
        transaction.executeWithoutResult(status -> quizRepository.findById(quizId).ifPresent(quiz -> {
            quiz.setStatus(QuizStatus.FAILED);
            quiz.setErrorMessage(reason);
            quizRepository.save(quiz);
        }));
    }

    // A short reason the teacher can read
    private String describe(Exception e) {
        String text;
        if (e instanceof StatusRuntimeException grpc) {
            Status status = grpc.getStatus();
            text = switch (status.getCode()) {
                case NOT_FOUND -> "Course not found";
                case UNAVAILABLE, DEADLINE_EXCEEDED -> "The service is not available, try again later (" + status.getCode() + ")";
                default -> status.getCode() + (status.getDescription() == null ? "" : ": " + status.getDescription());
            };
        } else {
            text = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
        return text.length() > MAX_ERROR_LENGTH ? text.substring(0, MAX_ERROR_LENGTH) : text;
    }
}
