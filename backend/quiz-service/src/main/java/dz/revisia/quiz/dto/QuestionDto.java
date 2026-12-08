package dz.revisia.quiz.dto;

import java.util.List;

// explanation is null when the viewer is a student
public record QuestionDto(Long id, int position, String text, String explanation, List<ChoiceDto> choices) { }
