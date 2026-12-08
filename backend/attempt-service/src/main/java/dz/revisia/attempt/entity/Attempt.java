package dz.revisia.attempt.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "attempts")
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ids of other services' data: plain numbers (their databases are not ours to read)
    @Column(name = "quiz_id", nullable = false)
    private Long quizId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(nullable = false)
    private int score;

    @Column(name = "max_score", nullable = false)
    private int maxScore;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    // saving the attempt saves its answers too (cascade)
    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptAnswer> answers = new ArrayList<>();

    protected Attempt() { } // required by JPA

    public Attempt(Long quizId, Long studentId, int score, int maxScore) {
        this.quizId = quizId;
        this.studentId = studentId;
        this.score = score;
        this.maxScore = maxScore;
    }

    public void addAnswer(AttemptAnswer answer) {
        answer.setAttempt(this);
        answers.add(answer);
    }

    public Long getId() { return id; }
    public Long getQuizId() { return quizId; }
    public Long getStudentId() { return studentId; }
    public int getScore() { return score; }
    public int getMaxScore() { return maxScore; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public List<AttemptAnswer> getAnswers() { return answers; }
}
