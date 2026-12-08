package dz.revisia.attempt.config;

import dz.revisia.proto.AiServiceGrpc;
import dz.revisia.proto.QuizServiceGrpc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.client.GrpcChannelFactory;

/**
 * The gRPC clients. The address of each channel ("quiz", "ai") is configured in
 * config-repo/attempt-service.yml (spring.grpc.client.channel.<name>.target): Eureka only knows the HTTP ports.
 */
@Configuration
public class GrpcClientsConfig {

    @Bean
    public QuizServiceGrpc.QuizServiceBlockingStub quizStub(GrpcChannelFactory channels) {
        return QuizServiceGrpc.newBlockingStub(channels.createChannel("quiz"));
    }

    @Bean
    public AiServiceGrpc.AiServiceBlockingStub aiStub(GrpcChannelFactory channels) {
        return AiServiceGrpc.newBlockingStub(channels.createChannel("ai"));
    }
}
