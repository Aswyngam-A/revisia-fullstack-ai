package dz.revisia.attempt.seed;

import dz.revisia.attempt.dto.SubmitAttemptRequest.AnswerInput;
import dz.revisia.attempt.entity.Attempt;
import dz.revisia.attempt.entity.AttemptAnswer;
import dz.revisia.attempt.repository.AttemptRepository;
import dz.revisia.attempt.service.Grader;
import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.AnswerKeyChoice;
import dz.revisia.proto.AnswerKeyQuestion;
import dz.revisia.proto.GetAnswerKeyRequest;
import dz.revisia.proto.QuizServiceGrpc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fills attempt_db with random attempts by the seeded students on the 2 seeded quizzes, so the dashboard
 * has data. Runs only with the "seed" profile:
 *   java -jar attempt-service.jar --spring.profiles.active=seed
 * quiz-service must be running (we ask it for the answer key over gRPC, like a real submission).
 * Seed order: user-service, course-service, quiz-service, then this one.
 */
@Component
@Profile("seed")
public class AttemptSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AttemptSeeder.class);

    private static final long FIRST_STUDENT_ID = 101; // same ids as user-service's seed
    private static final long[] QUIZ_IDS = {1, 2};    // the 2 quizzes seeded by quiz-service
    // Chance to answer each question correctly, by position: some questions are clearly harder,
    // so the "most missed questions" ranking of the dashboard is not flat.
    private static final double[] CHANCE_CORRECT = {0.80, 0.40, 0.65, 0.55, 0.30};
    private static final double CHANCE_SKIP = 0.05;
    private static final double CHANCE_TAKE_QUIZ = 0.90;
    private static final double CHANCE_RETAKE = 0.25;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final QuizServiceGrpc.QuizServiceBlockingStub quizStub;
    private final Grader grader;
    private final AttemptRepository attempts;
    private final int studentCount;

    public AttemptSeeder(JdbcTemplate jdbc, TransactionTemplate transaction,
                         QuizServiceGrpc.QuizServiceBlockingStub quizStub, Grader grader,
                         AttemptRepository attempts, @Value("${seed.student-count:40}") int studentCount) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.quizStub = quizStub;
        this.grader = grader;
        this.attempts = attempts;
        this.studentCount = studentCount;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbc.queryForObject("select count(*) from attempts", Integer.class);
        if (existing != null && existing > 0) {
            return; // already seeded: do nothing
        }

        // fixed seed of the random generator: the same data every time (easy to compare during a demo)
        Random random = new Random(42);
        int[] created = {0};
        // One transaction: all the attempts or none (same reason as the other seeders)
        transaction.executeWithoutResult(status -> {
            for (long quizId : QUIZ_IDS) {
                AnswerKey key = quizStub.getAnswerKey(GetAnswerKeyRequest.newBuilder().setQuizId(quizId).build());
                for (int s = 0; s < studentCount; s++) {
                    long studentId = FIRST_STUDENT_ID + s;
                    if (random.nextDouble() > CHANCE_TAKE_QUIZ) {
                        continue; // this student did not take this quiz
                    }
                    int times = random.nextDouble() < CHANCE_RETAKE ? 2 : 1;
                    for (int t = 0; t < times; t++) {
                        save(quizId, studentId, key, random);
                        created[0]++;
                    }
                }
            }
        });
        log.info("Seed done: {} attempts on {} quizzes by {} students", created[0], QUIZ_IDS.length, studentCount);
    }

    private void save(long quizId, long studentId, AnswerKey key, Random random) {
        // build the answers a student could send, then grade them with the real rule (Grader)
        List<AnswerInput> answers = new ArrayList<>();
        List<AnswerKeyQuestion> questions = key.getQuestionsList();
        for (int i = 0; i < questions.size(); i++) {
            AnswerKeyQuestion q = questions.get(i);
            if (random.nextDouble() < CHANCE_SKIP) {
                continue; // left unanswered = missed
            }
            boolean right = random.nextDouble() < CHANCE_CORRECT[i % CHANCE_CORRECT.length];
            answers.add(new AnswerInput(q.getQuestionId(), right ? q.getCorrectChoiceId() : wrongChoice(q, random)));
        }
        Grader.Graded graded = grader.grade(key, answers);

        Attempt attempt = new Attempt(quizId, studentId, graded.score(), graded.maxScore());
        graded.questions().forEach(r ->
                attempt.addAnswer(new AttemptAnswer(r.questionId(), r.chosenChoiceId(), r.correct())));
        attempts.save(attempt);
    }

    private long wrongChoice(AnswerKeyQuestion q, Random random) {
        List<AnswerKeyChoice> wrong = q.getChoicesList().stream()
                .filter(c -> c.getChoiceId() != q.getCorrectChoiceId()).toList();
        return wrong.get(random.nextInt(wrong.size())).getChoiceId();
    }
}
