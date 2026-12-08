package dz.revisia.ai.service;

import dz.revisia.ai.dto.QuizDraft;
import dz.revisia.proto.Difficulty;
import dz.revisia.proto.ExplainAnswerRequest;
import dz.revisia.proto.GenerateQuizRequest;
import dz.revisia.proto.GeneratedChoice;
import dz.revisia.proto.GeneratedQuestion;
import dz.revisia.proto.GeneratedQuiz;
import io.grpc.Status;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/**
 * The real AI: calls Gemini (default) or Groq (profile "groq") through Spring AI.
 * Which provider is used is only configuration (config-repo/ai-service*.yml).
 */
@Service
@Profile("!stub")
public class LlmQuizAi implements QuizAi {

    private static final Logger log = LoggerFactory.getLogger(LlmQuizAi.class);
    private static final int MAX_ATTEMPTS = 2; // the first try + one retry when the quiz is invalid

    private final ChatClient chatClient;
    private final Resource generatePrompt;
    private final Resource explainPrompt;
    private final int maxCourseChars;

    public LlmQuizAi(ChatClient.Builder chatClientBuilder,
                     @Value("classpath:/prompts/generate-quiz.st") Resource generatePrompt,
                     @Value("classpath:/prompts/explain.st") Resource explainPrompt,
                     @Value("${ai.max-course-chars}") int maxCourseChars,
                     @Value("${spring.ai.openai.api-key}") String apiKey) {
        if (apiKey.isBlank() || apiKey.equals("not-set")) {
            // fail at startup with a clear message instead of a 401 on the first quiz
            throw new IllegalStateException(
                    "No API key: set GEMINI_API_KEY (or GROQ_API_KEY with the groq profile), or start with the stub profile");
        }
        this.chatClient = chatClientBuilder.build();
        this.generatePrompt = generatePrompt;
        this.explainPrompt = explainPrompt;
        this.maxCourseChars = maxCourseChars;
    }

    @Override
    public GeneratedQuiz generateQuiz(GenerateQuizRequest request) {
        String courseText = truncate(request.getCourseText());
        List<String> problems = List.of();
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            // .entity(...) asks the model for JSON and converts it into our record
            QuizDraft draft = chatClient.prompt()
                    .user(u -> u.text(generatePrompt)
                            .param("questionCount", request.getQuestionCount())
                            .param("difficulty", difficultyInFrench(request.getDifficulty()))
                            .param("courseTitle", request.getCourseTitle())
                            .param("courseText", courseText))
                    .call()
                    .entity(QuizDraft.class);

            problems = QuizValidator.problems(draft, request.getQuestionCount());
            if (problems.isEmpty()) {
                return toProto(draft);
            }
            log.warn("Attempt {}/{}: the AI returned an invalid quiz: {}", attempt, MAX_ATTEMPTS, problems);
        }
        throw Status.INTERNAL
                .withDescription("The AI returned an invalid quiz " + MAX_ATTEMPTS + " times: " + problems)
                .asRuntimeException();
    }

    @Override
    public void explainAnswer(ExplainAnswerRequest request, Consumer<String> onChunk, BooleanSupplier cancelled) {
        String choices = "- " + String.join("\n- ", request.getChoicesList());
        // stream() returns a Flux: the model's text arrives piece by piece; each piece goes to onChunk at once
        chatClient.prompt()
                .user(u -> u.text(explainPrompt)
                        .param("questionText", request.getQuestionText())
                        .param("choices", choices)
                        .param("studentChoice", request.getStudentChoice())
                        .param("correctChoice", request.getCorrectChoice())
                        .param("explanation", request.getExplanation()))
                .stream()
                .content()
                .takeWhile(piece -> !cancelled.getAsBoolean()) // stop paying for tokens if the client left
                .doOnNext(onChunk)
                .blockLast();
    }

    private String truncate(String text) {
        if (text.length() <= maxCourseChars) {
            return text;
        }
        log.info("Course text truncated from {} to {} characters", text.length(), maxCourseChars);
        return text.substring(0, maxCourseChars);
    }

    private String difficultyInFrench(Difficulty difficulty) {
        return switch (difficulty) {
            case EASY -> "facile";
            case HARD -> "difficile";
            default -> "moyen";
        };
    }

    private GeneratedQuiz toProto(QuizDraft draft) {
        GeneratedQuiz.Builder quiz = GeneratedQuiz.newBuilder().setTitle(draft.title().trim());
        for (QuizDraft.QuestionDraft q : draft.questions()) {
            GeneratedQuestion.Builder question = GeneratedQuestion.newBuilder()
                    .setText(q.text().trim())
                    .setExplanation(q.explanation().trim());
            for (QuizDraft.ChoiceDraft c : q.choices()) {
                question.addChoices(GeneratedChoice.newBuilder().setText(c.text().trim()).setCorrect(c.correct()));
            }
            quiz.addQuestions(question);
        }
        return quiz.build();
    }
}
