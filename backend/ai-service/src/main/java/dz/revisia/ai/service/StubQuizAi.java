package dz.revisia.ai.service;

import dz.revisia.proto.ExplainAnswerRequest;
import dz.revisia.proto.GenerateQuizRequest;
import dz.revisia.proto.GeneratedChoice;
import dz.revisia.proto.GeneratedQuestion;
import dz.revisia.proto.GeneratedQuiz;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Fake AI for development: start with --spring.profiles.active=stub.
 * Lets quiz-service and attempt-service be built and tested without calling the real LLM.
 */
@Service
@Profile("stub")
public class StubQuizAi implements QuizAi {

    private static final long WORD_DELAY_MS = 150; // slow enough to SEE the streaming

    @Override
    public GeneratedQuiz generateQuiz(GenerateQuizRequest request) {
        GeneratedQuiz.Builder quiz = GeneratedQuiz.newBuilder()
                .setTitle("Quiz de test : " + request.getCourseTitle());
        for (int i = 1; i <= request.getQuestionCount(); i++) {
            GeneratedQuestion.Builder question = GeneratedQuestion.newBuilder()
                    .setText("Question " + i + " (" + request.getDifficulty() + ") sur « "
                            + request.getCourseTitle() + " » ?")
                    .setExplanation("Explication de la question " + i + " : la réponse correcte est la numéro "
                            + ((i % 4) + 1) + ".");
            int correct = i % 4; // the right answer moves from one question to the next
            for (int c = 0; c < 4; c++) {
                question.addChoices(GeneratedChoice.newBuilder()
                        .setText("Réponse " + (c + 1) + " de la question " + i)
                        .setCorrect(c == correct));
            }
            quiz.addQuestions(question);
        }
        return quiz.build();
    }

    @Override
    public void explainAnswer(ExplainAnswerRequest request, Consumer<String> onChunk, BooleanSupplier cancelled) {
        String text = "Tu as choisi « " + request.getStudentChoice() + " » mais la bonne réponse est « "
                + request.getCorrectChoice() + " ». " + request.getExplanation();
        for (String word : text.split(" ")) {
            if (cancelled.getAsBoolean()) {
                return; // the client closed the stream: stop working
            }
            onChunk.accept(word + " ");
            try {
                Thread.sleep(WORD_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
