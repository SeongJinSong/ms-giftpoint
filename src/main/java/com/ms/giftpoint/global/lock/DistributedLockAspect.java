package com.ms.giftpoint.global.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.Duration;

/**
 * 분산 락 AOP Aspect
 * - @DistributedLock 어노테이션이 적용된 메서드에 자동으로 분산 락 적용
 * - SpEL을 사용한 동적 락 키 생성
 * - 메서드 파라미터 기반 회원별 락 제어
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class DistributedLockAspect {

    private final DistributedLockService distributedLockService;

    @Around("@annotation(distributedLock)")
    public Object around(ProceedingJoinPoint joinPoint, DistributedLock distributedLock) throws Throwable {
        // 1. 파라미터에서 회원번호 추출
        Long memberNumber = extractMemberNumberFromParams(joinPoint);
        
        log.debug("분산 락 시도: memberNumber={}, method={}", 
                 memberNumber, joinPoint.getSignature().getName());

        // 3. 분산 락 획득 시도
        Duration lockTimeout = Duration.ofSeconds(distributedLock.lockTimeoutSeconds());
        Duration waitTimeout = Duration.ofSeconds(distributedLock.waitTimeoutSeconds());
        
        if (!distributedLockService.tryLock(memberNumber, lockTimeout, waitTimeout)) {
            String errorMessage = String.format("%s (회원번호: %d)", 
                                               distributedLock.failureMessage(), memberNumber);
            log.warn("분산 락 획득 실패: memberNumber={}, method={}", 
                    memberNumber, joinPoint.getSignature().getName());
            throw new IllegalStateException(errorMessage);
        }

        try {
            log.info("분산 락 획득 성공, 메서드 실행: memberNumber={}, method={}", 
                    memberNumber, joinPoint.getSignature().getName());
            
            // 4. 원본 메서드 실행
            Object result = joinPoint.proceed();
            
            log.debug("메서드 실행 완료: memberNumber={}, method={}", 
                     memberNumber, joinPoint.getSignature().getName());
            
            return result;
            
        } finally {
            // 5. 분산 락 해제
            distributedLockService.unlock(memberNumber);
            log.debug("분산 락 해제 완료: memberNumber={}", memberNumber);
        }
    }

    /**
     * 메서드 파라미터에서 회원번호 추출
     * - EarnPointRequest.memberNumber
     * - PointEarnCancel.memberNumber.value
     * - PointUse.memberNumber.value
     * - PointUseCancel.memberNumber.value
     */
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
            // EarnPointRequest의 경우
            if (firstParam.getClass().getSimpleName().equals("EarnPointRequest")) {
                java.lang.reflect.Method getMemberNumber = firstParam.getClass().getMethod("getMemberNumber");
                return (Long) getMemberNumber.invoke(firstParam);
            }
            
            // Domain Model들의 경우 (PointEarnCancel, PointUse, PointUseCancel)
            java.lang.reflect.Method getMemberNumber = firstParam.getClass().getMethod("getMemberNumber");
            Object memberNumber = getMemberNumber.invoke(firstParam);
            
            // MemberNumber.getValue() 호출
            java.lang.reflect.Method getValue = memberNumber.getClass().getMethod("getValue");
            return (Long) getValue.invoke(memberNumber);
            
        } catch (Exception e) {
            log.error("회원번호 추출 실패: paramType={}, method={}, error={}", 
                     firstParam.getClass().getSimpleName(), 
                     joinPoint.getSignature().getName(), 
                     e.getMessage());
            throw new IllegalArgumentException("회원번호 추출에 실패했습니다: " + firstParam.getClass().getSimpleName(), e);
        }
    }
}
