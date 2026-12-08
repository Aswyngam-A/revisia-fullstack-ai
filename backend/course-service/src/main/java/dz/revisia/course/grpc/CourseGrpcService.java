package dz.revisia.course.grpc;

import dz.revisia.course.entity.Course;
import dz.revisia.course.service.CourseService;
import dz.revisia.proto.CourseServiceGrpc;
import dz.revisia.proto.CourseText;
import dz.revisia.proto.GetCourseTextRequest;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.springframework.stereotype.Service;

/**
 * gRPC server side of course.proto. Spring Boot finds every bean extending a generated
 * *ImplBase class and publishes it on the gRPC port (spring.grpc.server.port).
 */
@Service
public class CourseGrpcService extends CourseServiceGrpc.CourseServiceImplBase {

    private final CourseService courseService;

    public CourseGrpcService(CourseService courseService) {
        this.courseService = courseService;
    }

    @Override
    public void getCourseText(GetCourseTextRequest request, StreamObserver<CourseText> responseObserver) {
        Course course = courseService.findCourse(request.getCourseId()).orElse(null);
        if (course == null) {
            // gRPC has its own status codes (the equivalent of HTTP 404 here is NOT_FOUND)
            responseObserver.onError(Status.NOT_FOUND
                    .withDescription("Course " + request.getCourseId() + " not found")
                    .asRuntimeException());
            return;
        }
        responseObserver.onNext(CourseText.newBuilder()
                .setTitle(course.getTitle())
                .setText(course.getExtractedText())
                .setTeacherId(course.getTeacherId())
                .build());
        responseObserver.onCompleted(); // unary call: exactly one response, then complete
    }
}
