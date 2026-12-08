package dz.revisia.quiz.graphql;

import dz.revisia.quiz.dto.QuestionDto;
import dz.revisia.quiz.dto.QuestionInput;
import dz.revisia.quiz.dto.QuizDto;
import dz.revisia.quiz.entity.Difficulty;
import dz.revisia.quiz.security.CurrentUser;
import dz.revisia.quiz.service.QuizRequestService;
import dz.revisia.quiz.service.QuizService;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL layer: only reads the arguments and the user, then calls the service.
 * The method names match the schema (schema.graphqls): myQuizzes, quiz, publishedQuizzes, ...
 */
@Controller
public class QuizGraphQlController {

    private final QuizService quizService;
    private final QuizRequestService quizRequestService;

    public QuizGraphQlController(QuizService quizService, QuizRequestService quizRequestService) {
        this.quizService = quizService;
        this.quizRequestService = quizRequestService;
    }

    @QueryMapping
    public List<QuizDto> myQuizzes(@ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                                   @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizService.myQuizzes(CurrentUser.fromHeaders(userId, role));
    }

    @QueryMapping
    public QuizDto quiz(@Argument Long id,
                        @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                        @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizService.getQuiz(CurrentUser.fromHeaders(userId, role), id);
    }

    @QueryMapping
    public List<QuizDto> publishedQuizzes(
            @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
            @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizService.publishedQuizzes(CurrentUser.fromHeaders(userId, role));
    }

    @MutationMapping
    public QuestionDto updateQuestion(@Argument Long id, @Argument QuestionInput input,
                                      @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                                      @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizService.updateQuestion(CurrentUser.fromHeaders(userId, role), id, input);
    }

    @MutationMapping
    public boolean deleteQuestion(@Argument Long id,
                                  @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                                  @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizService.deleteQuestion(CurrentUser.fromHeaders(userId, role), id);
    }

    @MutationMapping
    public QuizDto publishQuiz(@Argument Long id,
                               @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                               @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizService.publishQuiz(CurrentUser.fromHeaders(userId, role), id);
    }

    @MutationMapping
    public QuizDto requestQuiz(@Argument Long courseId, @Argument Difficulty difficulty, @Argument int questionCount,
                               @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                               @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return quizRequestService.requestQuiz(CurrentUser.fromHeaders(userId, role), courseId, difficulty, questionCount);
    }
}
