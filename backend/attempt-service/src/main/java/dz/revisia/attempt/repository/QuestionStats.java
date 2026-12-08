package dz.revisia.attempt.repository;

/** For one question: in how many attempts it was answered (= attempts of the quiz) and missed. */
public record QuestionStats(Long questionId, long total, long missed) { }
