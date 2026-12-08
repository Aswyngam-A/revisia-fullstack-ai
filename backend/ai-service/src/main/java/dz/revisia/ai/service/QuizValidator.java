package dz.revisia.ai.service;

import dz.revisia.ai.dto.QuizDraft;
import java.util.ArrayList;
import java.util.List;

/**
 * "The AI proposes": its output can be wrong (wrong count, two right answers...), so we check
 * every rule before anything is returned to quiz-service. Returns the list of problems (empty = valid).
 */
public final class QuizValidator {

    public static final int CHOICES_PER_QUESTION = 4;

    private QuizValidator() { }

    public static List<String> problems(QuizDraft quiz, int expectedQuestionCount) {
        List<String> problems = new ArrayList<>();
        if (quiz == null || quiz.questions() == null) {
            problems.add("no quiz returned");
            return problems;
        }
        if (isBlank(quiz.title())) {
            problems.add("empty title");
        }
        if (quiz.questions().size() != expectedQuestionCount) {
            problems.add("expected " + expectedQuestionCount + " questions but got " + quiz.questions().size());
        }
        int number = 0;
        for (QuizDraft.QuestionDraft question : quiz.questions()) {
            number++;
            if (question == null || isBlank(question.text())) {
                problems.add("question " + number + ": empty text");
                continue;
            }
            if (isBlank(question.explanation())) {
                problems.add("question " + number + ": empty explanation");
            }
            List<QuizDraft.ChoiceDraft> choices = question.choices();
            if (choices == null || choices.size() != CHOICES_PER_QUESTION) {
                problems.add("question " + number + ": needs " + CHOICES_PER_QUESTION + " choices");
                continue;
            }
            if (choices.stream().anyMatch(c -> c == null || isBlank(c.text()))) {
                problems.add("question " + number + ": a choice has no text");
            }
            long correct = choices.stream().filter(c -> c != null && c.correct()).count();
            if (correct != 1) {
                problems.add("question " + number + ": needs exactly one correct choice but has " + correct);
            }
        }
        return problems;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
