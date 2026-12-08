package dz.revisia.ai.grpc;

import dz.revisia.ai.service.QuizAi;
import dz.revisia.proto.AiServiceGrpc;
import dz.revisia.proto.ExplainAnswerRequest;
import dz.revisia.proto.ExplainChunk;
import dz.revisia.proto.GenerateQuizRequest;
import dz.revisia.proto.GeneratedQuiz;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import org.springframework.stereotype.Service;

/** gRPC server side of ai.proto: checks the input, then delegates to the QuizAi implementation. */
@Service
public class AiGrpcService extends AiServiceGrpc.AiServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(AiGrpcService.class);
    private static final int MIN_QUESTIONS = 5;
    private static final int MAX_QUESTIONS = 20;

    private final QuizAi quizAi;

    public AiGrpcService(QuizAi quizAi) {
        this.quizAi = quizAi;
    }

    @Override
    public void generateQuiz(GenerateQuizRequest request, StreamObserver<GeneratedQuiz> responseObserver) {
        if (request.getQuestionCount() < MIN_QUESTIONS || request.getQuestionCount() > MAX_QUESTIONS) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("question_count must be between " + MIN_QUESTIONS + " and " + MAX_QUESTIONS)
                    .asRuntimeException());
            return;
        }
        if (request.getCourseText().isBlank()) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("course_text is empty").asRuntimeException());
            return;
        }
        try {
            responseObserver.onNext(quizAi.generateQuiz(request));
            responseObserver.onCompleted(); // unary: one response, then done
        } catch (RuntimeException e) {
            responseObserver.onError(toStatus(e));
        }
    }

    @Override
    public void explainAnswer(ExplainAnswerRequest request, StreamObserver<ExplainChunk> responseObserver) {
        ServerCallStreamObserver<ExplainChunk> observer = (ServerCallStreamObserver<ExplainChunk>) responseObserver;
        // server-streaming: onNext is called MANY times (one per piece), onCompleted once at the end
        try {
            quizAi.explainAnswer(request,
                    piece -> observer.onNext(ExplainChunk.newBuilder().setText(piece).build()),
                    observer::isCancelled);
            if (!observer.isCancelled()) {
                observer.onCompleted();
            }
        } catch (RuntimeException e) {
            if (!observer.isCancelled()) {
                observer.onError(toStatus(e));
            }
        }
    }

    // A gRPC status we created is sent as is; anything else is a problem with the AI provider
    // (quota, overload, network...): UNAVAILABLE tells the caller it can try again later.
    private StatusRuntimeException toStatus(RuntimeException e) {
        if (e instanceof StatusRuntimeException status) {
            return status;
        }
        log.error("AI provider call failed", e);
        return Status.UNAVAILABLE.withDescription("The AI provider is not available: " + e.getClass().getSimpleName())
                .asRuntimeException();
    }
}
