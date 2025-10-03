package com.ms.giftpoint.domain.point.aspect;

import com.ms.giftpoint.domain.point.annotation.PointMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * 포인트 작업 메트릭 수집 AOP
 * {@code @PointMetrics} 어노테이션이 붙은 메서드의 실행 시간과 횟수를 자동으로 측정
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class PointMetricsAspect {

    private final MeterRegistry meterRegistry;

    @Around("@annotation(pointMetrics)")
    public Object measurePointOperation(ProceedingJoinPoint joinPoint, 
                                      @NonNull PointMetrics pointMetrics) throws Throwable {

        String operation = pointMetrics.operation();
        String metricName = pointMetrics.value();
        
        // 타이머 측정 시작
        Timer.Sample sample = Timer.start(meterRegistry);
        
        try {
            // 메서드 실행
            Object result = joinPoint.proceed();
            
            // 성공 카운터 증가
            Counter.builder(metricName + ".total")
                    .tag("operation", operation)
                    .tag("status", "success")
                    .register(meterRegistry)
                    .increment();
            
            log.debug("포인트 작업 메트릭 기록: operation={}, status=success", operation);
            
            return result;
            
        } catch (Exception e) {
            // 실패 카운터 증가
            Counter.builder(metricName + ".total")
                    .tag("operation", operation)
                    .tag("status", "error")
                    .tag("exception", e.getClass().getSimpleName())
                    .register(meterRegistry)
                    .increment();
            
            log.debug("포인트 작업 메트릭 기록: operation={}, status=error, exception={}", 
                    operation, e.getClass().getSimpleName());
            
            throw e;
            
        } finally {
            // 타이머 기록
            sample.stop(Timer.builder(metricName + ".duration")
                    .tag("operation", operation)
                    .register(meterRegistry));
        }
    }
}
