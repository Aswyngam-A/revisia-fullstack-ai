package dz.revisia.attempt.service;

import dz.revisia.attempt.dto.AttemptResult.QuestionResult;
import dz.revisia.attempt.dto.SubmitAttemptRequest.AnswerInput;
import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.AnswerKeyChoice;
import dz.revisia.proto.AnswerKeyQuestion;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The grading rule, with no network and no database so it can be unit tested.
 * 1 point per correct question. A question left unanswered counts as missed.
 * The score is always computed here from the answer key, never taken from the client.
 */
@Component
public class Grader {

    public record Graded(int score, int maxScore, List<QuestionResult> questions) { }

    public Graded grade(AnswerKey key, List<AnswerInput> answers) {
        // 1. index what the student sent, rejecting anything that does not fit the quiz
        Map<Long, Long> chosenByQuestion = new HashMap<>();
        for (AnswerInput a : answers == null ? List.<AnswerInput>of() : answers) {
            if (a == null || a.questionId() == null) {
                throw bad("Each answer needs a questionId");
            }
            AnswerKeyQuestion q = findQuestion(key, a.questionId());
            if (q == null) {
                throw bad("Question " + a.questionId() + " is not in this quiz");
            }
            if (chosenByQuestion.containsKey(a.questionId())) {
                throw bad("Question " + a.questionId() + " answered twice");
            }
            if (a.choiceId() != null && q.getChoicesList().stream().noneMatch(c -> c.getChoiceId() == a.choiceId())) {
                throw bad("Choice " + a.choiceId() + " does not belong to question " + a.questionId());
            }
            chosenByQuestion.put(a.questionId(), a.choiceId());
        }

        // 2. grade every question of the quiz (unanswered ones included)
        int score = 0;
        List<QuestionResult> results = new ArrayList<>();
        for (AnswerKeyQuestion q : key.getQuestionsList()) {
            Long chosen = chosenByQuestion.get(q.getQuestionId());
            boolean correct = chosen != null && chosen == q.getCorrectChoiceId();
            if (correct) {
                score++;
            }
            results.add(new QuestionResult(q.getQuestionId(), q.getText(), chosen, q.getCorrectChoiceId(),
                    correct, q.getExplanation()));
        }
        return new Graded(score, key.getQuestionsCount(), results);
    }

    private AnswerKeyQuestion findQuestion(AnswerKey key, long id) {
        return key.getQuestionsList().stream().filter(q -> q.getQuestionId() == id).findFirst().orElse(null);
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
