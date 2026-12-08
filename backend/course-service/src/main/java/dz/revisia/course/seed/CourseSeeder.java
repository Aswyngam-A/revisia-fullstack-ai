package dz.revisia.course.seed;

import dz.revisia.course.service.PdfService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Creates 2 sample courses (ids 1 and 2, owned by teacher 1) from the texts in resources/seed.
 * Runs only with the "seed" profile; does nothing if courses already exist.
 * The seeded quizzes of quiz-service refer to these two course ids.
 */
@Component
@Profile("seed")
public class CourseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CourseSeeder.class);
    private static final long TEACHER_ID = 1; // teacher1@revisia.dz, created by user-service's seed

    private record Sample(long id, String title, String textResource, String fileName) { }

    private static final List<Sample> SAMPLES = List.of(
            new Sample(1, "Introduction aux microservices", "seed/microservices.txt", "sample-microservices"),
            new Sample(2, "REST, GraphQL et gRPC", "seed/api-styles.txt", "sample-api-styles"));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final PdfService pdfService;
    private final Path storageDir;

    public CourseSeeder(JdbcTemplate jdbc, TransactionTemplate transaction, PdfService pdfService,
                        @Value("${storage.path}") String storagePath) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.pdfService = pdfService;
        this.storageDir = Path.of(storagePath);
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        Integer existing = jdbc.queryForObject("select count(*) from courses", Integer.class);
        if (existing != null && existing > 0) {
            return; // already seeded
        }
        Files.createDirectories(storageDir);

        List<Path> written = new ArrayList<>();
        try {
            // One transaction: both courses or none
            transaction.executeWithoutResult(status -> {
                for (Sample sample : SAMPLES) {
                    insert(sample, written);
                }
                // explicit ids were inserted, so move the id sequence past them
                jdbc.queryForObject("select setval('courses_id_seq', (select max(id) from courses))", Long.class);
            });
        } catch (RuntimeException e) {
            for (Path p : written) { // do not leave files without a database row
                Files.deleteIfExists(p);
            }
            throw e;
        }
        log.info("Seed done: {} sample courses", SAMPLES.size());
    }

    private void insert(Sample sample, List<Path> written) {
        try {
            String text = new ClassPathResource(sample.textResource()).getContentAsString(StandardCharsets.UTF_8);
            Path pdf = storageDir.resolve(sample.fileName() + ".pdf");
            Path cover = storageDir.resolve(sample.fileName() + ".png");

            new SamplePdfBuilder().build(text, pdf);
            written.add(pdf);
            pdfService.renderCover(pdf, cover);
            written.add(cover);

            // Same path as a real upload: the text stored in the database is the one extracted from the PDF
            jdbc.update("""
                    insert into courses (id, teacher_id, title, pdf_path, extracted_text, cover_image_path)
                    values (?, ?, ?, ?, ?, ?)""",
                    sample.id(), TEACHER_ID, sample.title(), pdf.getFileName().toString(),
                    pdfService.extractText(pdf), cover.getFileName().toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
