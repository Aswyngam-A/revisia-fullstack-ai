package dz.revisia.quiz.grpc;

import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.AnswerKeyChoice;
import dz.revisia.proto.AnswerKeyQuestion;
import dz.revisia.proto.GetAnswerKeyRequest;
import dz.revisia.proto.QuizServiceGrpc;
import dz.revisia.quiz.dto.AnswerKeyDto;
import dz.revisia.quiz.dto.ChoiceDto;
import dz.revisia.quiz.dto.QuestionDto;
import dz.revisia.quiz.service.QuizService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** gRPC server side of quiz.proto: internal use by attempt-service, not exposed by the gateway. */
@Service
public class QuizGrpcService extends QuizServiceGrpc.QuizServiceImplBase {

    private final QuizService quizService;

    public QuizGrpcService(QuizService quizService) {
        this.quizService = quizService;
    }

    @Override
    public void getAnswerKey(GetAnswerKeyRequest request, StreamObserver<AnswerKey> responseObserver) {
        AnswerKeyDto key;
        try {
            key = quizService.answerKey(request.getQuizId()); // the rule "PUBLISHED only" is in the service
        } catch (ResponseStatusException e) {
            Status status = e.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND) ? Status.NOT_FOUND : Status.INTERNAL;
            responseObserver.onError(status.withDescription(e.getReason()).asRuntimeException());
            return;
        }

        AnswerKey.Builder answer = AnswerKey.newBuilder()
                .setQuizId(key.quizId())
                .setTitle(key.title())
                .setTeacherId(key.teacherId());
        for (QuestionDto question : key.questions()) {
            AnswerKeyQuestion.Builder q = AnswerKeyQuestion.newBuilder()
                    .setQuestionId(question.id())
                    .setText(question.text())
                    .setExplanation(question.explanation());
            for (ChoiceDto choice : question.choices()) {
                q.addChoices(AnswerKeyChoice.newBuilder().setChoiceId(choice.id()).setText(choice.text()));
                if (Boolean.TRUE.equals(choice.correct())) {
                    q.setCorrectChoiceId(choice.id());
                }
            }
            answer.addQuestions(q);
        }
        responseObserver.onNext(answer.build());
        responseObserver.onCompleted();
    }
}
