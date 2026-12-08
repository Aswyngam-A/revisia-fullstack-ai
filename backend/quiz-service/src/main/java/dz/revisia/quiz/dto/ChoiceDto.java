package dz.revisia.quiz.dto;

// correct is a Boolean (nullable): it is null when the viewer is a student
public record ChoiceDto(Long id, int position, String text, Boolean correct) { }
