package dz.revisia.quiz.dto;

import java.util.List;

public record QuestionInput(String text, String explanation, List<ChoiceInput> choices) {

    public record ChoiceInput(String text, boolean correct) { }
}
