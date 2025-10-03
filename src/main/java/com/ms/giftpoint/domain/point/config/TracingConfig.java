package com.ms.giftpoint.domain.point.config;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.annotation.NewSpan;
import io.micrometer.tracing.annotation.SpanTag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Micrometer Tracing 설정
 * - 분산 추적을 위한 설정
 * - Zipkin, Jaeger 등과 연동 가능
 */
@Configuration
public class TracingConfig {

    /**
     * 커스텀 스팬 생성 서비스
     * 포인트 관련 작업에 대한 상세한 추적
     */
    @Bean
    public PointTracingService pointTracingService(Tracer tracer) {
        return new PointTracingService(tracer);
    }

    /**
     * 포인트 작업 추적 서비스
     */
    public static class PointTracingService {
        private final Tracer tracer;

        public PointTracingService(Tracer tracer) {
            this.tracer = tracer;
        }

        /**
         * 포인트 적립 작업 추적
         */
        @NewSpan("point-earn")
        public void traceEarnPoint(@SpanTag("memberNumber") Long memberNumber, 
                                 @SpanTag("amount") Long amount,
                                 @SpanTag("pointType") String pointType) {
            // 스팬에 추가 태그 설정
            tracer.nextSpan()
                .tag("operation", "earn")
                .tag("memberNumber", memberNumber.toString())
                .tag("amount", amount.toString())
                .tag("pointType", pointType)
                .start()
                .end();
        }

        /**
         * 포인트 사용 작업 추적
         */
        @NewSpan("point-use")
        public void traceUsePoint(@SpanTag("memberNumber") Long memberNumber,
                                @SpanTag("orderId") String orderId,
                                @SpanTag("amount") Long amount) {
            tracer.nextSpan()
                .tag("operation", "use")
                .tag("memberNumber", memberNumber.toString())
                .tag("orderId", orderId)
                .tag("amount", amount.toString())
                .start()
                .end();
        }

        /**
         * 포인트 취소 작업 추적
         */
        @NewSpan("point-cancel")
        public void traceCancelPoint(@SpanTag("memberNumber") Long memberNumber,
                                   @SpanTag("orderId") String orderId,
                                   @SpanTag("amount") Long amount,
                                   @SpanTag("cancelType") String cancelType) {
            tracer.nextSpan()
                .tag("operation", "cancel")
                .tag("memberNumber", memberNumber.toString())
                .tag("orderId", orderId)
                .tag("amount", amount.toString())
                .tag("cancelType", cancelType)
                .start()
                .end();
        }
    }
}
