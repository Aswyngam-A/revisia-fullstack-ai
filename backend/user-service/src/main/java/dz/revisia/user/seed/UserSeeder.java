package dz.revisia.user.seed;

import dz.revisia.user.entity.Role;
import java.util.Locale;
import net.datafaker.Faker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fills the users table with test data. Runs only with the "seed" profile:
 *   java -jar user-service.jar --spring.profiles.active=seed
 * Teachers get ids 1-3 and students ids 101-140: the other services' seed data refers to these ids.
 */
@Component
@Profile("seed")
public class UserSeeder implements ApplicationRunner {

    private static final String PASSWORD = "password123"; // test accounts only
    private static final int TEACHER_COUNT = 3;
    private static final long FIRST_STUDENT_ID = 101;

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final PasswordEncoder passwordEncoder;
    private final int studentCount;

    public UserSeeder(JdbcTemplate jdbc, TransactionTemplate transaction, PasswordEncoder passwordEncoder,
                      @Value("${seed.student-count:40}") int studentCount) { // change the number here
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.passwordEncoder = passwordEncoder;
        this.studentCount = studentCount;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbc.queryForObject("select count(*) from users", Integer.class);
        if (existing != null && existing > 0) {
            return; // already seeded: do nothing, so restarting never duplicates or overwrites
        }

        // One transaction: all the users or none. If the app is stopped half-way,
        // nothing is saved, so the "already seeded?" check above can be trusted.
        transaction.executeWithoutResult(status -> {
            Faker faker = new Faker(Locale.FRANCE);
            for (int i = 1; i <= TEACHER_COUNT; i++) {
                insert(i, "teacher" + i + "@revisia.dz", fullName(faker), Role.TEACHER);
            }
            for (int i = 1; i <= studentCount; i++) {
                insert(FIRST_STUDENT_ID - 1 + i, "student" + i + "@revisia.dz", fullName(faker), Role.STUDENT);
            }
            // we inserted explicit ids, so move the id sequence past them
            jdbc.queryForObject("select setval('users_id_seq', (select max(id) from users))", Long.class);
        });
        log.info("Seed done: {} teachers, {} students", TEACHER_COUNT, studentCount);
    }

    // first name + last name only (Datafaker's fullName() can add titles such as "Prof" or "M")
    private String fullName(Faker faker) {
        return faker.name().firstName() + " " + faker.name().lastName();
    }

    private void insert(long id, String email, String fullName, Role role) {
        jdbc.update("insert into users (id, email, password_hash, full_name, role) values (?, ?, ?, ?, ?)",
                id, email, passwordEncoder.encode(PASSWORD), fullName, role.name());
    }
}
