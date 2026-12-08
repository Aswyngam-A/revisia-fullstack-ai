package dz.revisia.attempt.controller;

import dz.revisia.attempt.dto.AttemptResult;
import dz.revisia.attempt.dto.SubmitAttemptRequest;
import dz.revisia.attempt.security.CurrentUser;
import dz.revisia.attempt.service.AttemptService;
import dz.revisia.attempt.service.ExplanationService;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/attempts")
public class AttemptController {

    private final AttemptService service;
    private final ExplanationService explanations;

    public AttemptController(AttemptService service, ExplanationService explanations) {
        this.service = service;
        this.explanations = explanations;
    }

    /** Students only. The student is the one in the token, never a field of the body. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResult submit(@RequestHeader(value = "X-User-Id", required = false) String userId,
                                @RequestHeader(value = "X-User-Role", required = false) String role,
                                @RequestBody SubmitAttemptRequest request) {
        CurrentUser user = CurrentUser.fromHeaders(userId, role);
        user.requireRole("STUDENT");
        return service.submit(user.id(), request);
    }

    /** Streams (SSE) the AI explanation of a question the student missed in their OWN attempt. */
    @GetMapping(value = "/{attemptId}/questions/{questionId}/explanation", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter explain(@RequestHeader(value = "X-User-Id", required = false) String userId,
                              @RequestHeader(value = "X-User-Role", required = false) String role,
                              @PathVariable Long attemptId, @PathVariable Long questionId) {
        CurrentUser user = CurrentUser.fromHeaders(userId, role);
        user.requireRole("STUDENT");
        return explanations.explain(user.id(), attemptId, questionId);
    }
}
