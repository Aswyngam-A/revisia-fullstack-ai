package dz.revisia.attempt.service;

import dz.revisia.attempt.dto.SubmitAttemptRequest.AnswerInput;
import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.AnswerKeyChoice;
import dz.revisia.proto.AnswerKeyQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Grading rule only: no network, no database, no AI. */
class GraderTest {

    private final Grader grader = new Grader();

    // Quiz: question 1 (choices 10,11, correct 10) and question 2 (choices 20,21, correct 21)
    private AnswerKey key() {
        return AnswerKey.newBuilder().setQuizId(1)
                .addQuestions(question(1, 10, 10, 11))
                .addQuestions(question(2, 21, 20, 21))
                .build();
    }

    private AnswerKeyQuestion question(long id, long correct, long... choices) {
        AnswerKeyQuestion.Builder b = AnswerKeyQuestion.newBuilder()
                .setQuestionId(id).setText("Q" + id).setExplanation("E" + id).setCorrectChoiceId(correct);
        for (long c : choices) {
            b.addChoices(AnswerKeyChoice.newBuilder().setChoiceId(c).setText("c" + c));
        }
        return b.build();
    }

    @Test
    void allCorrectGivesFullScore() {
        var g = grader.grade(key(), List.of(new AnswerInput(1L, 10L), new AnswerInput(2L, 21L)));
        assertEquals(2, g.score());
        assertEquals(2, g.maxScore());
    }

    @Test
    void wrongAnswerGivesNoPointAndShowsCorrection() {
        var g = grader.grade(key(), List.of(new AnswerInput(1L, 11L), new AnswerInput(2L, 21L)));
        assertEquals(1, g.score());
        assertFalse(g.questions().get(0).correct());
        assertEquals(10L, g.questions().get(0).correctChoiceId());
        assertEquals("E1", g.questions().get(0).explanation());
    }

    @Test
    void unansweredQuestionsCountAsMissed() {
        var g = grader.grade(key(), List.of(new AnswerInput(1L, 10L))); // question 2 absent
        assertEquals(1, g.score());
        assertEquals(2, g.maxScore());
        assertNull(g.questions().get(1).chosenChoiceId());

        var g2 = grader.grade(key(), List.of(new AnswerInput(1L, null), new AnswerInput(2L, null)));
        assertEquals(0, g2.score());
    }

    @Test
    void questionNotInQuizIsRejected() {
        assertThrows(ResponseStatusException.class, () -> grader.grade(key(), List.of(new AnswerInput(99L, 10L))));
    }

    @Test
    void choiceFromAnotherQuestionIsRejected() {
        // 20 is a choice of question 2, not of question 1
        assertThrows(ResponseStatusException.class, () -> grader.grade(key(), List.of(new AnswerInput(1L, 20L))));
    }

    @Test
    void duplicateQuestionIsRejected() {
        assertThrows(ResponseStatusException.class,
                () -> grader.grade(key(), List.of(new AnswerInput(1L, 10L), new AnswerInput(1L, 11L))));
    }
}
