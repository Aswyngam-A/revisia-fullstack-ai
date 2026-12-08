package dz.revisia.attempt.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class ExecutorConfig {

    /** Threads that read the AI stream and push it to the browsers: one per open explanation. */
    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService explanationExecutor() {
        return Executors.newFixedThreadPool(8);
    }
}
