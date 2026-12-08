package dz.revisia.attempt.service;

import dz.revisia.attempt.dto.AttemptResult;
import dz.revisia.attempt.dto.SubmitAttemptRequest;
import dz.revisia.attempt.entity.Attempt;
import dz.revisia.attempt.entity.AttemptAnswer;
import dz.revisia.attempt.repository.AttemptRepository;
import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.GetAnswerKeyRequest;
import dz.revisia.proto.QuizServiceGrpc;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AttemptService {

    private final QuizServiceGrpc.QuizServiceBlockingStub quizStub;
    private final AttemptRepository attempts;
    private final Grader grader;

    public AttemptService(QuizServiceGrpc.QuizServiceBlockingStub quizStub, AttemptRepository attempts, Grader grader) {
        this.quizStub = quizStub;
        this.attempts = attempts;
        this.grader = grader;
    }

    @Transactional
    public AttemptResult submit(Long studentId, SubmitAttemptRequest request) {
        if (request == null || request.quizId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quizId is required");
        }
        AnswerKey key = fetchAnswerKey(request.quizId());
        Grader.Graded graded = grader.grade(key, request.answers());

        Attempt attempt = new Attempt(request.quizId(), studentId, graded.score(), graded.maxScore());
        graded.questions().forEach(q ->
                attempt.addAnswer(new AttemptAnswer(q.questionId(), q.chosenChoiceId(), q.correct())));
        attempts.save(attempt);

        return new AttemptResult(attempt.getId(), request.quizId(), graded.score(), graded.maxScore(), graded.questions());
    }

    private AnswerKey fetchAnswerKey(Long quizId) {
        try {
            return quizStub.getAnswerKey(GetAnswerKeyRequest.newBuilder().setQuizId(quizId).build());
        } catch (StatusRuntimeException e) {
            // quiz-service says NOT_FOUND for missing AND not-published quizzes
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Quiz service unavailable");
        }
    }
}
