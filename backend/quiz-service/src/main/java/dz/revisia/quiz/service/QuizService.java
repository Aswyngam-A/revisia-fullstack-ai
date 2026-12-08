package dz.revisia.quiz.service;

import dz.revisia.quiz.dto.AnswerKeyDto;
import dz.revisia.quiz.dto.QuestionDto;
import dz.revisia.quiz.dto.QuestionInput;
import dz.revisia.quiz.dto.QuizDto;
import dz.revisia.quiz.entity.Choice;
import dz.revisia.quiz.entity.Question;
import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.entity.QuizStatus;
import dz.revisia.quiz.repository.QuestionRepository;
import dz.revisia.quiz.repository.QuizRepository;
import dz.revisia.quiz.security.CurrentUser;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The business rules live HERE (not in the screens, not in the GraphQL layer):
 *  - "the AI proposes, the teacher decides": a student can only ever get a PUBLISHED quiz, without the answers;
 *  - a teacher only touches their own quizzes;
 *  - questions are editable only while the quiz is a DRAFT; publishing is only possible from DRAFT.
 */
@Service
@Transactional
public class QuizService {

    private static final String TEACHER = "TEACHER";
    private static final String STUDENT = "STUDENT";

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;

    public QuizService(QuizRepository quizRepository, QuestionRepository questionRepository) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
    }

    // ---------- queries ----------

    @Transactional(readOnly = true)
    public List<QuizDto> myQuizzes(CurrentUser user) {
        user.requireRole(TEACHER);
        return quizRepository.findByTeacherIdOrderByCreatedAtDesc(user.id()).stream()
                .map(q -> QuizDto.from(q, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public QuizDto getQuiz(CurrentUser user, Long quizId) {
        Quiz quiz = quizRepository.findById(quizId).orElseThrow(() -> notFound("Quiz not found"));
        if (TEACHER.equals(user.role())) {
            requireOwner(user, quiz);
            return QuizDto.from(quiz, true);
        }
        // Student: anything that is not PUBLISHED does not exist for them (same answer as an unknown id)
        if (quiz.getStatus() != QuizStatus.PUBLISHED) {
            throw notFound("Quiz not found");
        }
        return QuizDto.from(quiz, false);
    }

    @Transactional(readOnly = true)
    public List<QuizDto> publishedQuizzes(CurrentUser user) {
        // Asked from the database with status = PUBLISHED, and always without the answers
        return quizRepository.findByStatusOrderByPublishedAtDesc(QuizStatus.PUBLISHED).stream()
                .map(q -> QuizDto.from(q, false))
                .toList();
    }

    /**
     * Internal call from attempt-service (gRPC), not from a browser. The answer key exists ONLY for a
     * PUBLISHED quiz: a draft, a failed quiz or an unknown id all answer "not found", so the correct
     * answers cannot leak before the teacher has published.
     */
    @Transactional(readOnly = true)
    public AnswerKeyDto answerKey(Long quizId) {
        Quiz quiz = quizRepository.findById(quizId).orElseThrow(() -> notFound("Quiz not found"));
        if (quiz.getStatus() != QuizStatus.PUBLISHED) {
            throw notFound("Quiz not found");
        }
        return new AnswerKeyDto(quiz.getId(), quiz.getTitle(), quiz.getTeacherId(),
                QuizDto.from(quiz, true).questions());
    }

    // ---------- mutations (teacher, own quiz, DRAFT) ----------

    public QuestionDto updateQuestion(CurrentUser user, Long questionId, QuestionInput input) {
        Question question = editableQuestion(user, questionId);
        validate(input);

        question.setText(input.text().trim());
        question.setExplanation(input.explanation().trim());
        // Same 4 rows, new content: the choice ids stay stable for the screen
        for (int i = 0; i < question.getChoices().size(); i++) {
            Choice choice = question.getChoices().get(i);
            choice.setText(input.choices().get(i).text().trim());
            choice.setCorrect(input.choices().get(i).correct());
        }
        return toDto(questionRepository.save(question));
    }

    public boolean deleteQuestion(CurrentUser user, Long questionId) {
        Question question = editableQuestion(user, questionId);
        Quiz quiz = question.getQuiz();
        quiz.getQuestions().remove(question); // orphanRemoval deletes it from the database
        int position = 1;
        for (Question remaining : quiz.getQuestions()) {
            remaining.setPosition(position++); // no gap in the numbering
        }
        return true;
    }

    public QuizDto publishQuiz(CurrentUser user, Long quizId) {
        user.requireRole(TEACHER);
        Quiz quiz = quizRepository.findById(quizId).orElseThrow(() -> notFound("Quiz not found"));
        requireOwner(user, quiz);
        if (quiz.getStatus() != QuizStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only a DRAFT quiz can be published (this one is " + quiz.getStatus() + ")");
        }
        if (quiz.getQuestions().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A quiz without questions cannot be published");
        }
        quiz.setStatus(QuizStatus.PUBLISHED);
        quiz.setPublishedAt(LocalDateTime.now());
        return QuizDto.from(quiz, true);
    }

    // ---------- helpers ----------

    // The question, if the user may edit it: teacher + owner of the quiz + quiz still a DRAFT
    private Question editableQuestion(CurrentUser user, Long questionId) {
        user.requireRole(TEACHER);
        Question question = questionRepository.findById(questionId).orElseThrow(() -> notFound("Question not found"));
        Quiz quiz = question.getQuiz();
        requireOwner(user, quiz);
        if (quiz.getStatus() != QuizStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Questions can only be edited while the quiz is a DRAFT (this one is " + quiz.getStatus() + ")");
        }
        return question;
    }

    private void requireOwner(CurrentUser user, Quiz quiz) {
        if (!quiz.getTeacherId().equals(user.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This quiz belongs to another teacher");
        }
    }

    // Same rules as the AI output validator: 4 choices, exactly one correct, nothing empty
    private void validate(QuestionInput input) {
        if (input == null || isBlank(input.text()) || isBlank(input.explanation())) {
            throw badRequest("The question text and the explanation are required");
        }
        List<QuestionInput.ChoiceInput> choices = input.choices();
        if (choices == null || choices.size() != 4) {
            throw badRequest("A question needs exactly 4 choices");
        }
        if (choices.stream().anyMatch(c -> isBlank(c.text()))) {
            throw badRequest("A choice cannot be empty");
        }
        if (choices.stream().filter(QuestionInput.ChoiceInput::correct).count() != 1) {
            throw badRequest("Exactly one choice must be correct");
        }
    }

    private QuestionDto toDto(Question q) {
        return new QuestionDto(q.getId(), q.getPosition(), q.getText(), q.getExplanation(),
                q.getChoices().stream()
                        .map(c -> new dz.revisia.quiz.dto.ChoiceDto(c.getId(), c.getPosition(), c.getText(), c.isCorrect()))
                        .toList());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
