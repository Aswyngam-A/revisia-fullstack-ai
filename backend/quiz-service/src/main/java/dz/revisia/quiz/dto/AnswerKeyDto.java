package dz.revisia.quiz.dto;

import java.util.List;

/** The full answer key of a published quiz: the questions with their choices, explanations and correct flags. */
public record AnswerKeyDto(Long quizId, String title, Long teacherId, List<QuestionDto> questions) { }
