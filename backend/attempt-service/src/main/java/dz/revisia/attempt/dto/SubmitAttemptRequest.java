package dz.revisia.attempt.dto;

import java.util.List;

/** Body of POST /api/attempts. The student id is NOT here: it comes from the verified token. */
public record SubmitAttemptRequest(Long quizId, List<AnswerInput> answers) {

    /** choiceId may be null: question left unanswered. */
    public record AnswerInput(Long questionId, Long choiceId) { }
}
