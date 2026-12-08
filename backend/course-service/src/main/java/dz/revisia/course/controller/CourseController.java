package dz.revisia.course.controller;

import dz.revisia.course.dto.CourseResponse;
import dz.revisia.course.security.CurrentUser;
import dz.revisia.course.service.CourseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    // multipart/form-data: the only practical way to send a file in one HTTP request
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse upload(@RequestHeader(value = "X-User-Id", required = false) String userId,
                                 @RequestHeader(value = "X-User-Role", required = false) String role,
                                 @RequestParam("title") String title,
                                 @RequestParam("file") MultipartFile file) {
        CurrentUser current = CurrentUser.fromHeaders(userId, role);
        current.requireRole("TEACHER"); // students get 403
        return courseService.upload(current.id(), title, file);
    }

    // Any logged-in user (teacher or student) can see a cover: it is shown on the quiz cards
    @GetMapping("/{id}/cover")
    public ResponseEntity<byte[]> cover(@RequestHeader(value = "X-User-Id", required = false) String userId,
                                        @RequestHeader(value = "X-User-Role", required = false) String role,
                                        @PathVariable Long id) {
        CurrentUser.fromHeaders(userId, role); // 401 if the request did not come through the gateway
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(courseService.getCover(id));
    }
}
