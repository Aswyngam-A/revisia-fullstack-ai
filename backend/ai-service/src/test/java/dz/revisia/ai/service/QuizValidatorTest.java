package dz.revisia.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dz.revisia.ai.dto.QuizDraft;
import dz.revisia.ai.dto.QuizDraft.ChoiceDraft;
import dz.revisia.ai.dto.QuizDraft.QuestionDraft;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

// No LLM call here: we only check the rules applied to what the AI returns.
class QuizValidatorTest {

    private QuestionDraft question(int correctChoices, int choiceCount, String explanation) {
        List<ChoiceDraft> choices = new ArrayList<>();
        for (int i = 0; i < choiceCount; i++) {
            choices.add(new ChoiceDraft("réponse " + i, i < correctChoices));
        }
        return new QuestionDraft("Question ?", explanation, choices);
    }

    private QuizDraft quiz(int questionCount, QuestionDraft question) {
        List<QuestionDraft> questions = new ArrayList<>();
        for (int i = 0; i < questionCount; i++) {
            questions.add(question);
        }
        return new QuizDraft("Titre", questions);
    }

    @Test
    void validQuizHasNoProblem() {
        assertTrue(QuizValidator.problems(quiz(5, question(1, 4, "parce que")), 5).isEmpty());
    }

    @Test
    void rejectsWrongQuestionCount() {
        List<String> problems = QuizValidator.problems(quiz(4, question(1, 4, "parce que")), 5);
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("expected 5 questions but got 4"));
    }

    @Test
    void rejectsTwoCorrectAnswers() {
        List<String> problems = QuizValidator.problems(quiz(5, question(2, 4, "parce que")), 5);
        assertTrue(problems.stream().anyMatch(p -> p.contains("exactly one correct choice but has 2")));
    }

    @Test
    void rejectsNoCorrectAnswer() {
        List<String> problems = QuizValidator.problems(quiz(5, question(0, 4, "parce que")), 5);
        assertTrue(problems.stream().anyMatch(p -> p.contains("but has 0")));
    }

    @Test
    void rejectsWrongNumberOfChoices() {
        List<String> problems = QuizValidator.problems(quiz(5, question(1, 3, "parce que")), 5);
        assertTrue(problems.stream().anyMatch(p -> p.contains("needs 4 choices")));
    }

    @Test
    void rejectsEmptyExplanation() {
        List<String> problems = QuizValidator.problems(quiz(5, question(1, 4, " ")), 5);
        assertTrue(problems.stream().anyMatch(p -> p.contains("empty explanation")));
    }

    @Test
    void rejectsMissingQuiz() {
        assertEquals(List.of("no quiz returned"), QuizValidator.problems(null, 5));
    }
}
