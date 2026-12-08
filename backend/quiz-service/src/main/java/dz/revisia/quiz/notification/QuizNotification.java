package dz.revisia.quiz.notification;

import dz.revisia.quiz.entity.QuizStatus;

/** What the teacher receives when a generation ends: DRAFT (ready) or FAILED. */
public record QuizNotification(Long quizId, QuizStatus status) { }
