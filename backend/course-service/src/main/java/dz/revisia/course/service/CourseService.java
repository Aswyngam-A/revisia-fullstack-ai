package dz.revisia.course.service;

import dz.revisia.course.dto.CourseResponse;
import dz.revisia.course.entity.Course;
import dz.revisia.course.repository.CourseRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CourseService {

    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final CourseRepository courseRepository;
    private final PdfService pdfService;
    private final Path storageDir;

    public CourseService(CourseRepository courseRepository, PdfService pdfService,
                         @Value("${storage.path}") String storagePath) {
        this.courseRepository = courseRepository;
        this.pdfService = pdfService;
        this.storageDir = Path.of(storagePath);
    }

    public CourseResponse upload(Long teacherId, String title, MultipartFile file) {
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title is required");
        }
        if (file == null || file.isEmpty() || !isPdf(file)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A PDF file is required");
        }

        // The file name is ours (random), never the one sent by the client: no path tricks possible
        String name = UUID.randomUUID().toString();
        Path pdfPath = storageDir.resolve(name + ".pdf");
        Path coverPath = storageDir.resolve(name + ".png");
        try {
            Files.createDirectories(storageDir);
            file.transferTo(pdfPath);

            // Extracted once here, so quiz generation never has to read the PDF again
            String text = pdfService.extractText(pdfPath);
            if (text.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "This PDF contains no text (scanned document?)");
            }
            pdfService.renderCover(pdfPath, coverPath);

            // We store the file names only; the folder comes from the configuration
            Course course = courseRepository.save(
                    new Course(teacherId, title.trim(), pdfPath.getFileName().toString(), text,
                            coverPath.getFileName().toString()));
            return new CourseResponse(course.getId(), course.getTitle());
        } catch (IOException e) {
            deleteQuietly(pdfPath, coverPath);
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The PDF could not be read");
        } catch (RuntimeException e) {
            deleteQuietly(pdfPath, coverPath); // do not leave orphan files when the upload fails
            throw e;
        }
    }

    /** Used by the gRPC layer: empty if the course does not exist. */
    public Optional<Course> findCourse(Long courseId) {
        return courseRepository.findById(courseId);
    }

    /** The PNG bytes of the cover, or 404 if the course (or its file) does not exist. */
    public byte[] getCover(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        Path cover = storageDir.resolve(course.getCoverImagePath());
        try {
            return Files.readAllBytes(cover);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cover image not found");
        }
    }

    // A real PDF starts with "%PDF-": the Content-Type sent by the client can be faked
    private boolean isPdf(MultipartFile file) {
        try (var in = file.getInputStream()) {
            return java.util.Arrays.equals(in.readNBytes(PDF_MAGIC.length), PDF_MAGIC);
        } catch (IOException e) {
            return false;
        }
    }

    private void deleteQuietly(Path... paths) {
        for (Path p : paths) {
            try {
                Files.deleteIfExists(p);
            } catch (IOException ignored) {
                // nothing more we can do
            }
        }
    }
}
