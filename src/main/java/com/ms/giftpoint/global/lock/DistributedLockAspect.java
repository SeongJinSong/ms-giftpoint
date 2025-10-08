package com.ms.giftpoint.global.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.Duration;

/**
 * 분산 락 AOP Aspect
 * - @DistributedLock 어노테이션이 적용된 메서드에 자동으로 분산 락 적용
 * - 메서드 파라미터 기반 회원별 락 제어 (record/bean 모두 지원)
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class DistributedLockAspect {

    private final DistributedLockService distributedLockService;

    @Around("@annotation(distributedLock)")
    public Object around(ProceedingJoinPoint joinPoint, DistributedLock distributedLock) throws Throwable {
        Long memberNumber = extractMemberNumberFromParams(joinPoint);

        log.debug("분산 락 시도: memberNumber={}, method={}", memberNumber, joinPoint.getSignature().getName());

        Duration lockTimeout = Duration.ofSeconds(distributedLock.lockTimeoutSeconds());
        Duration waitTimeout = Duration.ofSeconds(distributedLock.waitTimeoutSeconds());

        if (!distributedLockService.tryLock(memberNumber, lockTimeout, waitTimeout)) {
            String errorMessage = String.format("%s (회원번호: %d)", distributedLock.failureMessage(), memberNumber);
            log.warn("분산 락 획득 실패: memberNumber={}, method={}", memberNumber, joinPoint.getSignature().getName());
            throw new IllegalStateException(errorMessage);
        }

        try {
            log.info("분산 락 획득 성공, 메서드 실행: memberNumber={}, method={}", memberNumber, joinPoint.getSignature().getName());
            return joinPoint.proceed();
        } finally {
            distributedLockService.unlock(memberNumber);
            log.debug("분산 락 해제 완료: memberNumber={}", memberNumber);
        }
    }

    private Long extractMemberNumberFromParams(ProceedingJoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            throw new IllegalArgumentException("메서드 파라미터가 없습니다");
        }
        Object firstParam = args[0];
        if (firstParam == null) {
            throw new IllegalArgumentException("첫 번째 파라미터가 null입니다");
        }

        try {
            Class<?> clazz = firstParam.getClass();

            // 1) record 스타일: memberNumber()
            try {
                Method memberNumberMethod = clazz.getMethod("memberNumber");
                Object memberNumberObj = memberNumberMethod.invoke(firstParam);
                Method valueMethod = memberNumberObj.getClass().getMethod("value");
                return (Long) valueMethod.invoke(memberNumberObj);
            } catch (NoSuchMethodException ignore) { }

            // 2) bean 스타일: getMemberNumber()
            try {
                Method getMemberNumber = clazz.getMethod("getMemberNumber");
                Object memberNumberObj = getMemberNumber.invoke(firstParam);
                if (memberNumberObj instanceof Long l) {
                    return l; // EarnPointRequest 같은 단순 Long
                }
                Method valueMethod = memberNumberObj.getClass().getMethod("value");
                return (Long) valueMethod.invoke(memberNumberObj);
            } catch (NoSuchMethodException ignore) { }

            // 3) EarnPointRequest 특례 (필드가 Long)
            if (clazz.getSimpleName().equals("EarnPointRequest")) {
                Method getMemberNumber = clazz.getMethod("getMemberNumber");
                return (Long) getMemberNumber.invoke(firstParam);
            }

            throw new NoSuchMethodException("memberNumber accessor not found");
        } catch (Exception e) {
            log.error("회원번호 추출 실패: paramType={}, method={}, error={}",
                    (args[0] != null ? args[0].getClass().getSimpleName() : "null"),
                    joinPoint.getSignature().getName(),
                    e.getMessage());
            throw new IllegalArgumentException("회원번호 추출에 실패했습니다: " + firstParam.getClass().getSimpleName(), e);
        }
    }
}
