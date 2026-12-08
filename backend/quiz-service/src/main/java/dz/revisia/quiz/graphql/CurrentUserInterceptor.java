package dz.revisia.quiz.graphql;

import java.util.Map;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * A GraphQL resolver does not see the HTTP headers. This interceptor copies the two headers set by the
 * gateway (X-User-Id, X-User-Role) into the GraphQL context, where the resolvers read them (@ContextValue).
 */
@Component
public class CurrentUserInterceptor implements WebGraphQlInterceptor {

    static final String USER_ID = "userId";
    static final String USER_ROLE = "userRole";

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest request, Chain chain) {
        String userId = request.getHeaders().getFirst("X-User-Id");
        String role = request.getHeaders().getFirst("X-User-Role");
        if (userId != null && role != null) {
            request.configureExecutionInput((input, builder) ->
                    builder.graphQLContext(Map.of(USER_ID, userId, USER_ROLE, role)).build());
        }
        return chain.next(request);
    }
}
