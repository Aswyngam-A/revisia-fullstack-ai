package dz.revisia.quiz.entity;

/** GENERATING -> DRAFT -> PUBLISHED  (or GENERATING -> FAILED). Only PUBLISHED quizzes are ever shown to students. */
public enum QuizStatus {
    GENERATING,
    DRAFT,
    PUBLISHED,
    FAILED
}
