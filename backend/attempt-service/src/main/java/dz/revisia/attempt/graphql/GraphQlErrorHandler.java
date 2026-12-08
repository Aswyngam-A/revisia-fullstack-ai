package dz.revisia.attempt.graphql;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** Turns the exceptions of the service (401, 403, 404, 400, 409) into readable GraphQL errors. */
@ControllerAdvice
public class GraphQlErrorHandler {

    @GraphQlExceptionHandler
    public GraphQLError handle(ResponseStatusException e, DataFetchingEnvironment env) {
        ErrorType type = switch (e.getStatusCode().value()) {
            case 401 -> ErrorType.UNAUTHORIZED;
            case 403 -> ErrorType.FORBIDDEN;
            case 404 -> ErrorType.NOT_FOUND;
            default -> ErrorType.BAD_REQUEST; // 400 invalid input, 409 wrong status
        };
        return GraphqlErrorBuilder.newError(env)
                .errorType(type)
                .message(e.getReason())
                .build();
    }
}
