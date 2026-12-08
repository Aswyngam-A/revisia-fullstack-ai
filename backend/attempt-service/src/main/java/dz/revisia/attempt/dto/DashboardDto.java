package dz.revisia.attempt.dto;

import java.util.List;

/** Dashboard of a quiz. `missed` holds ALL questions, worst first; the GraphQL field cuts it at `limit`. */
public record DashboardDto(Long quizId, int attemptCount, double averageScore, int maxScore,
                           List<MissedQuestion> missed) {

    public record MissedQuestion(Long questionId, String questionText, double missRate) { }
}
