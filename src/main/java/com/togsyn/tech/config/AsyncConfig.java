package com.togsyn.tech.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    /**
     * Dedicated, bounded pool for fire-and-forget Keycloak notification
     * calls (e.g. password reset email dispatch). Deliberately NOT using
     * the JVM's common ForkJoinPool — that pool is shared with parallel
     * streams elsewhere in the app, and an unbounded/shared pool means a
     * slow Keycloak/SMTP relay could starve unrelated background work.
     */
    @Bean(name = "passwordResetExecutor")
    public Executor passwordResetExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("pwd-reset-");
        executor.initialize();
        return executor;
    }
}