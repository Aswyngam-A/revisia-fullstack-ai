package dz.revisia.attempt.graphql;

import dz.revisia.attempt.dto.DashboardDto;
import dz.revisia.attempt.dto.DashboardDto.MissedQuestion;
import dz.revisia.attempt.security.CurrentUser;
import dz.revisia.attempt.service.DashboardService;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

/** GraphQL layer: reads arguments and user, calls the service. Names match schema.graphqls. */
@Controller
public class DashboardGraphQlController {

    private final DashboardService service;

    public DashboardGraphQlController(DashboardService service) {
        this.service = service;
    }

    @QueryMapping
    public DashboardDto dashboard(@Argument Long quizId,
                                  @ContextValue(name = CurrentUserInterceptor.USER_ID, required = false) String userId,
                                  @ContextValue(name = CurrentUserInterceptor.USER_ROLE, required = false) String role) {
        return service.dashboard(CurrentUser.fromHeaders(userId, role), quizId);
    }

    /** The field with an argument: the list is already sorted, we only cut it at `limit`. */
    @SchemaMapping(typeName = "Dashboard", field = "mostMissedQuestions")
    public List<MissedQuestion> mostMissedQuestions(DashboardDto dashboard, @Argument int limit) {
        return service.top(dashboard, limit);
    }
}
