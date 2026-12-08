package dz.revisia.attempt.service;

import dz.revisia.attempt.dto.DashboardDto;
import dz.revisia.attempt.dto.DashboardDto.MissedQuestion;
import dz.revisia.attempt.repository.AttemptRepository;
import dz.revisia.attempt.repository.QuestionStats;
import dz.revisia.attempt.security.CurrentUser;
import dz.revisia.proto.AnswerKey;
import dz.revisia.proto.AnswerKeyQuestion;
import dz.revisia.proto.GetAnswerKeyRequest;
import dz.revisia.proto.QuizServiceGrpc;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final AttemptRepository attempts;
    private final QuizServiceGrpc.QuizServiceBlockingStub quizStub;

    public DashboardService(AttemptRepository attempts, QuizServiceGrpc.QuizServiceBlockingStub quizStub) {
        this.attempts = attempts;
        this.quizStub = quizStub;
    }

    @Transactional(readOnly = true)
    public DashboardDto dashboard(CurrentUser user, Long quizId) {
        user.requireRole("TEACHER");
        AnswerKey key = fetchKey(quizId);
        // only the teacher who owns the quiz sees its statistics
        if (key.getTeacherId() != user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This quiz belongs to another teacher");
        }

        long count = attempts.countByQuizId(quizId);
        Double average = attempts.averageScore(quizId);

        // the question texts are not in our database: they come from the answer key
        Map<Long, AnswerKeyQuestion> questions = key.getQuestionsList().stream()
                .collect(Collectors.toMap(AnswerKeyQuestion::getQuestionId, Function.identity()));
        List<MissedQuestion> missed = attempts.questionStats(quizId).stream()
                .filter(s -> s.missed() > 0 && questions.containsKey(s.questionId()))
                .map(s -> new MissedQuestion(s.questionId(), questions.get(s.questionId()).getText(), missRate(s)))
                .sorted(Comparator.comparingDouble(MissedQuestion::missRate).reversed()
                        .thenComparing(MissedQuestion::questionId)) // same rate: stable order
                .toList();

        return new DashboardDto(quizId, (int) count, average == null ? 0 : average, key.getQuestionsCount(), missed);
    }

    /** The `limit` most missed questions (the list is already sorted). */
    public List<MissedQuestion> top(DashboardDto dashboard, int limit) {
        if (limit < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit must be at least 1");
        }
        return dashboard.missed().stream().limit(limit).toList();
    }

    private double missRate(QuestionStats s) {
        return (double) s.missed() / s.total();
    }

    private AnswerKey fetchKey(Long quizId) {
        try {
            return quizStub.getAnswerKey(GetAnswerKeyRequest.newBuilder().setQuizId(quizId).build());
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Quiz service unavailable");
        }
    }
}
