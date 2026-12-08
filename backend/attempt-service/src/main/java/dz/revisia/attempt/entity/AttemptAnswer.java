package dz.revisia.attempt.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "attempt_answers")
public class AttemptAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id")
    private Attempt attempt;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    // null when the student left the question unanswered
    @Column(name = "chosen_choice_id")
    private Long chosenChoiceId;

    @Column(nullable = false)
    private boolean correct;

    protected AttemptAnswer() { } // required by JPA

    public AttemptAnswer(Long questionId, Long chosenChoiceId, boolean correct) {
        this.questionId = questionId;
        this.chosenChoiceId = chosenChoiceId;
        this.correct = correct;
    }

    public Long getId() { return id; }
    public Attempt getAttempt() { return attempt; }
    public void setAttempt(Attempt attempt) { this.attempt = attempt; }
    public Long getQuestionId() { return questionId; }
    public Long getChosenChoiceId() { return chosenChoiceId; }
    public boolean isCorrect() { return correct; }
}
