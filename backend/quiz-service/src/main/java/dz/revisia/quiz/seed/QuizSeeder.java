package dz.revisia.quiz.seed;

import dz.revisia.quiz.seed.SeedQuizzes.SeedQuestion;
import dz.revisia.quiz.seed.SeedQuizzes.SeedQuiz;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Creates 3 PUBLISHED sample quizzes (ids 1 to 3, owned by teacher 1) on the sample courses 1 and 2 (quiz 3 = backup quiz for the demo).
 * Runs only with the "seed" profile; does nothing if quizzes already exist. No AI call: fixed content.
 * attempt-service's seed refers to these two quiz ids.
 */
@Component
@Profile("seed")
public class QuizSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(QuizSeeder.class);
    private static final long TEACHER_ID = 1; // teacher1@revisia.dz, created by user-service's seed

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public QuizSeeder(JdbcTemplate jdbc, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbc.queryForObject("select count(*) from quizzes", Integer.class);
        if (existing != null && existing > 0) {
            return; // already seeded
        }
        // One transaction: all quizzes or none
        transaction.executeWithoutResult(status -> {
            SeedQuizzes.ALL.forEach(this::insert);
            // explicit quiz ids were inserted, so move the id sequence past them
            jdbc.queryForObject("select setval('quizzes_id_seq', (select max(id) from quizzes))", Long.class);
        });
        log.info("Seed done: {} published quizzes", SeedQuizzes.ALL.size());
    }

    private void insert(SeedQuiz quiz) {
        jdbc.update("""
                insert into quizzes (id, course_id, teacher_id, title, difficulty, question_count, status, published_at)
                values (?, ?, ?, ?, ?, ?, 'PUBLISHED', now())""",
                quiz.id(), quiz.courseId(), TEACHER_ID, quiz.title(), quiz.difficulty().name(), quiz.questions().size());

        int position = 1;
        for (SeedQuestion question : quiz.questions()) {
            Long questionId = jdbc.queryForObject(
                    "insert into questions (quiz_id, position, text, explanation) values (?, ?, ?, ?) returning id",
                    Long.class, quiz.id(), position++, question.text(), question.explanation());
            int choicePosition = 1;
            for (String choice : question.choices()) {
                jdbc.update("insert into choices (question_id, position, text, correct) values (?, ?, ?, ?)",
                        questionId, choicePosition, choice, choicePosition == question.correct());
                choicePosition++;
            }
        }
    }
}
