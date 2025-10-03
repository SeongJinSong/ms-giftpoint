package com.ms.giftpoint.domain.point.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 포인트 작업 메트릭 수집을 위한 어노테이션
 * AOP를 통해 자동으로 메트릭을 수집
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PointMetrics {
    
    /**
     * 메트릭 이름
     */
    String value() default "point.operation";
    
    /**
     * 작업 타입 (earn, use, cancel 등)
     */
    String operation() default "unknown";
    
    /**
     * 설명
     */
    String description() default "Point operation metric";
}
