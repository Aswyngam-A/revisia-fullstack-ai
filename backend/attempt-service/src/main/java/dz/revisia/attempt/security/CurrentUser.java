package dz.revisia.attempt.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * The user making the request, read from the headers added by the gateway (X-User-Id, X-User-Role).
 * Every business service has the same small class.
 */
public record CurrentUser(Long id, String role) {

    public static CurrentUser fromHeaders(String userId, String role) {
        if (userId == null || role == null) {
            // the request did not come through the gateway, or the token was not checked
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        return new CurrentUser(Long.valueOf(userId), role);
    }

    /** Throws 403 if the user does not have the required role. */
    public void requireRole(String required) {
        if (!required.equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role " + required + " required");
        }
    }
}
