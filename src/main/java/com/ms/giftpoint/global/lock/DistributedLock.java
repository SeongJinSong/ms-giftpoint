package com.ms.giftpoint.global.lock;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Duration;

/**
 * 분산 락 어노테이션
 * - 회원별 동시성 제어를 위한 AOP 어노테이션
 * - 메서드 실행 전 자동으로 분산 락 획득/해제
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DistributedLock {
    
    // SpEL 대신 파라미터에서 자동으로 회원번호 추출
    
    /**
     * 락 유지 시간 (초)
     * 기본값: 10초
     */
    long lockTimeoutSeconds() default 10L;
    
    /**
     * 락 획득 대기 시간 (초)
     * 기본값: 5초
     */
    long waitTimeoutSeconds() default 5L;
    
    /**
     * 락 획득 실패 시 예외 메시지
     */
    String failureMessage() default "처리 중입니다. 잠시 후 다시 시도해주세요.";
}
