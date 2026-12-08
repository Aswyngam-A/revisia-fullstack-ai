package dz.revisia.quiz.config;

import java.util.concurrent.Executor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync // makes the @Async annotation work: the method then runs on another thread
public class AsyncConfig {

    /**
     * The threads that generate quizzes in the background. The pool is deliberately SMALL: each
     * generation calls the LLM, and the free quota is limited. Extra requests wait in the queue.
     */
    @Bean("quizGenerationExecutor")
    public Executor quizGenerationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("quiz-gen-");
        return executor;
    }
}
