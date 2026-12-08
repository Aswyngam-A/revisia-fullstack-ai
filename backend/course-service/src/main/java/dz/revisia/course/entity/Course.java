package dz.revisia.course.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "courses")
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Owner. Only a number: the users live in user-service's database, which we never read.
    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(nullable = false)
    private String title;

    @Column(name = "pdf_path", nullable = false, length = 500)
    private String pdfPath;

    // Text of the PDF, extracted once at upload and reused for every quiz generation
    @Column(name = "extracted_text", nullable = false, columnDefinition = "TEXT")
    private String extractedText;

    @Column(name = "cover_image_path", length = 500)
    private String coverImagePath;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Course() { } // required by JPA

    public Course(Long teacherId, String title, String pdfPath, String extractedText, String coverImagePath) {
        this.teacherId = teacherId;
        this.title = title;
        this.pdfPath = pdfPath;
        this.extractedText = extractedText;
        this.coverImagePath = coverImagePath;
    }

    public Long getId() { return id; }
    public Long getTeacherId() { return teacherId; }
    public String getTitle() { return title; }
    public String getPdfPath() { return pdfPath; }
    public String getExtractedText() { return extractedText; }
    public String getCoverImagePath() { return coverImagePath; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
