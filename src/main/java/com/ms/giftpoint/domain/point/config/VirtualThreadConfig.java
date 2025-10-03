package com.ms.giftpoint.domain.point.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Virtual Threads 설정
 * Java 21의 Virtual Threads를 활용한 비동기 처리
 */
@Configuration
@EnableAsync
public class VirtualThreadConfig {

    /**
     * Virtual Thread 기반 TaskExecutor
     * Java 21의 Virtual Threads를 활용한 경량 스레드 처리
     * 포인트 처리 시 성능 향상을 위한 경량 스레드 사용
     */
    @Bean("virtualThreadExecutor")
    public Executor virtualThreadExecutor() {
        // Java 21 Virtual Threads 사용
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 포인트 배치 처리용 Executor
     * 만료 처리, 정산 등 배치 작업에 사용
     * Virtual Threads로 대량의 배치 작업 처리
     */
    @Bean("pointBatchExecutor")
    public Executor pointBatchExecutor() {
        // Virtual Threads로 배치 작업 처리
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 포인트 만료 처리용 Executor
     * 만료된 포인트 정리 작업에 사용
     */
    @Bean("pointExpirationExecutor")
    public Executor pointExpirationExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
