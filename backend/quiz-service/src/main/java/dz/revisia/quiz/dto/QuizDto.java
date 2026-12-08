package dz.revisia.quiz.dto;

import dz.revisia.quiz.entity.Difficulty;
import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.entity.QuizStatus;
import java.util.List;

public record QuizDto(Long id, Long courseId, String title, Difficulty difficulty, int questionCount,
                      QuizStatus status, String errorMessage, String createdAt, String publishedAt,
                      String coverUrl, List<QuestionDto> questions) {

    /**
     * @param revealAnswers true for the teacher who owns the quiz; false for students: the correct flags
     *                      and the explanations are then left out (null), so they can never leak.
     */
    public static QuizDto from(Quiz quiz, boolean revealAnswers) {
        List<QuestionDto> questions = quiz.getQuestions().stream()
                .map(q -> new QuestionDto(q.getId(), q.getPosition(), q.getText(),
                        revealAnswers ? q.getExplanation() : null,
                        q.getChoices().stream()
                                .map(c -> new ChoiceDto(c.getId(), c.getPosition(), c.getText(),
                                        revealAnswers ? c.isCorrect() : null))
                                .toList()))
                .toList();
        return new QuizDto(quiz.getId(), quiz.getCourseId(), quiz.getTitle(), quiz.getDifficulty(),
                quiz.getQuestionCount(), quiz.getStatus(), quiz.getErrorMessage(),
                quiz.getCreatedAt().toString(),
                quiz.getPublishedAt() == null ? null : quiz.getPublishedAt().toString(),
                "/api/courses/" + quiz.getCourseId() + "/cover", // course-service serves it: no cross-database read
                questions);
    }
}
