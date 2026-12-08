package dz.revisia.attempt.service;

import dz.revisia.attempt.entity.Attempt;
import dz.revisia.attempt.entity.AttemptAnswer;
import dz.revisia.attempt.repository.AttemptRepository;
import dz.revisia.proto.AiServiceGrpc;
import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.AnswerKeyChoice;
import dz.revisia.proto.AnswerKeyQuestion;
import dz.revisia.proto.ExplainAnswerRequest;
import dz.revisia.proto.ExplainChunk;
import dz.revisia.proto.GetAnswerKeyRequest;
import dz.revisia.proto.QuizServiceGrpc;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Streamed explanation of a missed question:
 * ai-service --(gRPC server-streaming)--> here --(SSE)--> browser.
 */
@Service
public class ExplanationService {

    private static final Logger log = LoggerFactory.getLogger(ExplanationService.class);

    private final AttemptRepository attempts;
    private final QuizServiceGrpc.QuizServiceBlockingStub quizStub;
    private final AiServiceGrpc.AiServiceBlockingStub aiStub;
    private final ExecutorService executor;

    public ExplanationService(AttemptRepository attempts, QuizServiceGrpc.QuizServiceBlockingStub quizStub,
                              AiServiceGrpc.AiServiceBlockingStub aiStub, ExecutorService explanationExecutor) {
        this.attempts = attempts;
        this.quizStub = quizStub;
        this.aiStub = aiStub;
        this.executor = explanationExecutor;
    }

    /**
     * Checks the rules, then starts the stream. The checks run BEFORE the SSE connection is opened,
     * so a refused request gets a normal HTTP error (403/404/409) and not a stream.
     */
    public SseEmitter explain(Long studentId, Long attemptId, Long questionId) {
        ExplainAnswerRequest request = buildRequest(studentId, attemptId, questionId);

        SseEmitter emitter = new SseEmitter(0L); // no timeout of our own: the AI call has its own deadline
        // the gRPC call lives in a cancellable context: cancelling it stops ai-service's work
        Context.CancellableContext context = Context.current().withCancellation();
        emitter.onCompletion(() -> context.cancel(null)); // browser closed or finished
        emitter.onError(e -> context.cancel(null));
        emitter.onTimeout(() -> context.cancel(null));

        executor.execute(() -> context.run(() -> stream(request, emitter)));
        return emitter;
    }

    private void stream(ExplainAnswerRequest request, SseEmitter emitter) {
        try {
            Iterator<ExplainChunk> chunks = aiStub.explainAnswer(request);
            while (chunks.hasNext()) {
                // JSON, not raw text: SSE would swallow a leading space, and tokens often start with one
                emitter.send(SseEmitter.event().name("chunk").data(Map.of("text", chunks.next().getText())));
            }
            emitter.send(SseEmitter.event().name("done").data("ok"));
            emitter.complete();
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() != Status.Code.CANCELLED) { // CANCELLED = the browser left
                log.warn("Explanation stream failed: {}", e.getStatus());
                sendError(emitter, "The AI is not available right now, try again later");
            }
        } catch (IOException e) {
            // the browser disconnected while we were sending: nothing more to do
        } catch (RuntimeException e) {
            log.error("Explanation stream failed", e);
            sendError(emitter, "Unexpected error");
        }
    }

    private void sendError(SseEmitter emitter, String message) {
        try {
            emitter.send(SseEmitter.event().name("error").data(message));
            emitter.complete();
        } catch (IOException | IllegalStateException ignored) {
            // connection already gone
        }
    }

    @Transactional(readOnly = true)
    ExplainAnswerRequest buildRequest(Long studentId, Long attemptId, Long questionId) {
        // 1. the attempt must be the caller's own (someone else's = 404, we do not reveal it exists)
        Attempt attempt = attempts.findByIdAndStudentId(attemptId, studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        AttemptAnswer answer = attempt.getAnswers().stream()
                .filter(a -> a.getQuestionId().equals(questionId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not in this attempt"));
        // 2. only a missed question is explained (a correct one has nothing to explain)
        if (answer.isCorrect()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This question was answered correctly");
        }

        // 3. the texts come from quiz-service (we do not store them)
        AnswerKey key = fetchKey(attempt.getQuizId());
        AnswerKeyQuestion q = key.getQuestionsList().stream()
                .filter(x -> x.getQuestionId() == questionId).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));

        ExplainAnswerRequest.Builder request = ExplainAnswerRequest.newBuilder()
                .setQuestionText(q.getText())
                .setExplanation(q.getExplanation())
                .setStudentChoice(answer.getChosenChoiceId() == null
                        ? "(no answer)" : choiceText(q, answer.getChosenChoiceId()))
                .setCorrectChoice(choiceText(q, q.getCorrectChoiceId()));
        q.getChoicesList().forEach(c -> request.addChoices(c.getText()));
        return request.build();
    }

    private String choiceText(AnswerKeyQuestion q, long choiceId) {
        return q.getChoicesList().stream().filter(c -> c.getChoiceId() == choiceId)
                .map(AnswerKeyChoice::getText).findFirst().orElse("?");
    }

    private AnswerKey fetchKey(Long quizId) {
        try {
            return quizStub.getAnswerKey(GetAnswerKeyRequest.newBuilder().setQuizId(quizId).build());
        } catch (StatusRuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Quiz service unavailable");
        }
    }
}
