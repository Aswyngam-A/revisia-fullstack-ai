package dz.revisia.ai.dto;

import java.util.List;

/** The quiz as the LLM returns it (JSON). Not trusted until QuizValidator has checked it. */
public record QuizDraft(String title, List<QuestionDraft> questions) {

    public record QuestionDraft(String text, String explanation, List<ChoiceDraft> choices) { }

    public record ChoiceDraft(String text, boolean correct) { }
}
