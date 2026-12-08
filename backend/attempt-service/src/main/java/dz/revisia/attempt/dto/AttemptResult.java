package dz.revisia.attempt.dto;

import java.util.List;

/** What the student gets back after submitting: score + per question the correction. */
public record AttemptResult(Long attemptId, Long quizId, int score, int maxScore, List<QuestionResult> questions) {

    public record QuestionResult(Long questionId, String text, Long chosenChoiceId, Long correctChoiceId,
                                 boolean correct, String explanation) { }
}
