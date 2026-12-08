package dz.revisia.quiz.notification;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Server-Sent Events (SSE): the browser opens ONE long HTTP request and the server pushes events on it
 * whenever it wants. One list of open connections per teacher (a teacher can have several tabs).
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis(); // the browser reconnects after that

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long teacherId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<SseEmitter> mine = emitters.computeIfAbsent(teacherId, id -> new CopyOnWriteArrayList<>());
        mine.add(emitter);
        // forget the connection when it ends for any reason (closed tab, timeout, error)
        emitter.onCompletion(() -> mine.remove(emitter));
        emitter.onTimeout(() -> mine.remove(emitter));
        emitter.onError(e -> mine.remove(emitter));
        try {
            // sent at once: it starts the HTTP response, so the client knows it is connected
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException e) {
            mine.remove(emitter);
        }
        return emitter;
    }

    /** Pushes the notification to every open connection of this teacher (nobody listening: nothing happens). */
    public void send(Long teacherId, QuizNotification notification) {
        for (SseEmitter emitter : emitters.getOrDefault(teacherId, List.of())) {
            try {
                emitter.send(SseEmitter.event().name("quiz").data(notification));
            } catch (IOException | IllegalStateException e) {
                log.debug("Dropping a closed SSE connection of teacher {}", teacherId);
                emitters.get(teacherId).remove(emitter);
            }
        }
    }
}
