package com.ms.giftpoint.domain.point.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 관찰 가능성 설정
 * Micrometer를 사용한 메트릭 수집
 */
@Configuration
public class ObservabilityConfig {

    /**
     * 포인트 적립 카운터
     */
    @Bean
    public Counter pointEarnCounter(MeterRegistry meterRegistry) {
        return Counter.builder("point.earn.total")
                .description("Total number of point earn operations")
                .tag("operation", "earn")
                .register(meterRegistry);
    }

    /**
     * 포인트 사용 카운터
     */
    @Bean
    public Counter pointUseCounter(MeterRegistry meterRegistry) {
        return Counter.builder("point.use.total")
                .description("Total number of point use operations")
                .tag("operation", "use")
                .register(meterRegistry);
    }

    /**
     * 포인트 적립 취소 카운터
     */
    @Bean
    public Counter pointEarnCancelCounter(MeterRegistry meterRegistry) {
        return Counter.builder("point.earn.cancel.total")
                .description("Total number of point earn cancel operations")
                .tag("operation", "earn_cancel")
                .register(meterRegistry);
    }

    /**
     * 포인트 사용 취소 카운터
     */
    @Bean
    public Counter pointUseCancelCounter(MeterRegistry meterRegistry) {
        return Counter.builder("point.use.cancel.total")
                .description("Total number of point use cancel operations")
                .tag("operation", "use_cancel")
                .register(meterRegistry);
    }

    /**
     * 포인트 적립 타이머
     */
    @Bean
    public Timer pointEarnTimer(MeterRegistry meterRegistry) {
        return Timer.builder("point.earn.duration")
                .description("Duration of point earn operations")
                .tag("operation", "earn")
                .register(meterRegistry);
    }

    /**
     * 포인트 사용 타이머
     */
    @Bean
    public Timer pointUseTimer(MeterRegistry meterRegistry) {
        return Timer.builder("point.use.duration")
                .description("Duration of point use operations")
                .tag("operation", "use")
                .register(meterRegistry);
    }
}