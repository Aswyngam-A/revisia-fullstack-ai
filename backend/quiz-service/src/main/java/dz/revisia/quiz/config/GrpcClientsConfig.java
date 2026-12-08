package dz.revisia.quiz.config;

import dz.revisia.proto.AiServiceGrpc;
import dz.revisia.proto.CourseServiceGrpc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.client.GrpcChannelFactory;

/**
 * The gRPC clients. The address of each channel ("course", "ai") is configured in
 * config-repo/quiz-service.yml (spring.grpc.client.channel.<name>.target): Eureka only knows the HTTP ports.
 */
@Configuration
public class GrpcClientsConfig {

    @Bean
    public CourseServiceGrpc.CourseServiceBlockingStub courseStub(GrpcChannelFactory channels) {
        return CourseServiceGrpc.newBlockingStub(channels.createChannel("course"));
    }

    @Bean
    public AiServiceGrpc.AiServiceBlockingStub aiStub(GrpcChannelFactory channels) {
        return AiServiceGrpc.newBlockingStub(channels.createChannel("ai"));
    }
}
