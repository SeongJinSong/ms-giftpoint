package com.ms.giftpoint.global.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.ReturnType;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Redis 기반 분산 락 서비스
 * - 회원별 포인트 작업 동시성 제어
 * - 멀티 인스턴스 환경에서 안전한 포인트 처리
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DistributedLockService {

    private final RedisTemplate<String, String> redisTemplate;
    
    private static final String LOCK_PREFIX = "lock:member:";
    private static final Duration DEFAULT_LOCK_TIMEOUT = Duration.ofSeconds(10); // 10초 타임아웃
    private static final Duration DEFAULT_WAIT_TIMEOUT = Duration.ofSeconds(5);  // 5초 대기
    
    /**
     * 회원별 분산 락 획득
     * 
     * @param memberNumber 회원번호
     * @param lockTimeout 락 유지 시간 (자동 해제)
     * @param waitTimeout 락 획득 대기 시간
     * @return 락 획득 성공 여부
     */
    public boolean tryLock(Long memberNumber, Duration lockTimeout, Duration waitTimeout) {
        String lockKey = LOCK_PREFIX + memberNumber;
        String lockValue = Thread.currentThread().getName() + ":" + System.currentTimeMillis();
        
        long startTime = System.currentTimeMillis();
        long waitTimeoutMs = waitTimeout.toMillis();
        
        while (System.currentTimeMillis() - startTime < waitTimeoutMs) {
            // SET key value EX seconds NX (원자적 락 획득)
            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(lockKey, lockValue, lockTimeout);
            
            if (Boolean.TRUE.equals(acquired)) {
                log.debug("분산 락 획득 성공: memberNumber={}, lockKey={}, value={}", 
                         memberNumber, lockKey, lockValue);
                return true;
            }
            
            // 100ms 대기 후 재시도
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("분산 락 대기 중 인터럽트 발생: memberNumber={}", memberNumber);
                return false;
            }
        }
        
        log.warn("분산 락 획득 실패 (타임아웃): memberNumber={}, waitTimeout={}ms", 
                memberNumber, waitTimeoutMs);
        return false;
    }
    
    /**
     * 기본 설정으로 락 획득 시도
     */
    public boolean tryLock(Long memberNumber) {
        return tryLock(memberNumber, DEFAULT_LOCK_TIMEOUT, DEFAULT_WAIT_TIMEOUT);
    }
    
    /**
     * 분산 락 해제
     * - Lua 스크립트로 안전한 락 해제 (소유자 검증)
     */
    public void unlock(Long memberNumber) {
        String lockKey = LOCK_PREFIX + memberNumber;
        String currentThread = Thread.currentThread().getName() + ":";
        
        // Lua 스크립트로 안전한 락 해제 (소유자만 해제 가능)
        String luaScript = """
            local key = KEYS[1]
            local currentThread = ARGV[1]
            local lockValue = redis.call('GET', key)
            if lockValue and string.find(lockValue, currentThread, 1, true) then
                return redis.call('DEL', key)
            else
                return 0
            end
            """;
        
        Long result = redisTemplate.execute(
            (connection) -> (Long) connection.eval(
                luaScript.getBytes(),
                ReturnType.INTEGER,
                1,
                lockKey.getBytes(),
                currentThread.getBytes()
            ),
            false
        );
        
        if (result != null && result == 1) {
            log.debug("분산 락 해제 성공: memberNumber={}, lockKey={}", memberNumber, lockKey);
        } else {
            log.warn("분산 락 해제 실패 (소유자 불일치): memberNumber={}, lockKey={}", memberNumber, lockKey);
        }
    }
    
    /**
     * 분산 락을 사용한 안전한 작업 실행
     * 
     * @param memberNumber 회원번호
     * @param task 실행할 작업
     * @param <T> 반환 타입
     * @return 작업 결과
     * @throws IllegalStateException 락 획득 실패 시
     */
    public <T> T executeWithLock(Long memberNumber, LockTask<T> task) {
        if (!tryLock(memberNumber)) {
            throw new IllegalStateException(
                "포인트 처리 중입니다. 잠시 후 다시 시도해주세요. (회원번호: " + memberNumber + ")");
        }
        
        try {
            log.info("분산 락 보호 하에 작업 실행: memberNumber={}", memberNumber);
            return task.execute();
        } finally {
            unlock(memberNumber);
        }
    }
    
    /**
     * 락 보호 하에 실행할 작업 인터페이스
     */
    @FunctionalInterface
    public interface LockTask<T> {
        T execute();
    }
}
