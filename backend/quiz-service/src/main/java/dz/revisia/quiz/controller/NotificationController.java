package dz.revisia.quiz.controller;

import dz.revisia.quiz.notification.NotificationService;
import dz.revisia.quiz.security.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // text/event-stream: the response stays open and events are pushed on it (the gateway route /api/quizzes/** covers it)
    @GetMapping(path = "/api/quizzes/notifications", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter notifications(@RequestHeader(value = "X-User-Id", required = false) String userId,
                                    @RequestHeader(value = "X-User-Role", required = false) String role) {
        CurrentUser current = CurrentUser.fromHeaders(userId, role);
        current.requireRole("TEACHER");
        return notificationService.subscribe(current.id());
    }
}
