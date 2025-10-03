package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.enums.ConfigKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Redis 서비스 (캐시 무효화 전용)
 * - 설정값 조회는 @Cacheable 사용
 * - 설정 변경 시 캐시 무효화만 담당
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisService {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 설정값 캐시 무효화
     */
    @CacheEvict(value = "config", key = "#key.name()")
    public void evictConfig(ConfigKey key) {
        log.info("설정값 캐시 무효화: {}", key);
    }

    /**
     * 모든 설정값 캐시 무효화
     */
    @CacheEvict(value = "config", allEntries = true)
    public void evictAllConfigs() {
        log.info("모든 설정값 캐시 무효화");
    }

    /**
     * 포인트 설정 캐시 무효화 (문자열 키)
     */
    public void evictConfigCache(String configKey) {
        log.info("포인트 설정 캐시 무효화: {}", configKey);
        redisTemplate.delete("pointConfig::" + configKey);
    }

    /**
     * 모든 포인트 설정 캐시 무효화
     */
    public void evictAllConfigCache() {
        log.info("모든 포인트 설정 캐시 무효화");
        redisTemplate.delete("pointConfig::*");
    }

    /**
     * 회원 포인트 캐시 무효화
     */
    @CacheEvict(value = {"memberPoint", "memberPointBalance", "memberPointMax"}, key = "#memberNumber")
    public void evictMemberPointCache(Long memberNumber) {
        log.info("회원 포인트 캐시 무효화: {}", memberNumber);
    }

    /**
     * 모든 회원 포인트 캐시 무효화
     */
    @CacheEvict(value = {"memberPoint", "memberPointBalance", "memberPointMax"}, allEntries = true)
    public void evictAllMemberPointCache() {
        log.info("모든 회원 포인트 캐시 무효화");
    }

    // ==================== 포인트 잔액 캐싱 (Redis 직접 사용) ====================

    private static final String BALANCE_KEY_PREFIX = "member:balance:";

    /**
     * 회원 포인트 잔액 조회 (Redis)
     * @return 캐시된 잔액, 없으면 null
     */
    public Long getMemberBalance(Long memberNumber) {
        String key = BALANCE_KEY_PREFIX + memberNumber;
        String cached = (String) redisTemplate.opsForValue().get(key);
        
        if (cached != null) {
            log.debug("Redis에서 잔액 조회: memberNumber={}, balance={}", memberNumber, cached);
            return Long.parseLong(cached);
        }
        
        log.debug("Redis 캐시 미스: memberNumber={}", memberNumber);
        return null;
    }

    /**
     * 회원 포인트 잔액 업데이트 (Redis) - Write-Through
     * @param memberNumber 회원번호
     * @param balance 새로운 잔액
     */
    public void setMemberBalance(Long memberNumber, Long balance) {
        String key = BALANCE_KEY_PREFIX + memberNumber;
        redisTemplate.opsForValue().set(key, balance.toString());
        log.info("Redis에 잔액 저장: memberNumber={}, balance={}", memberNumber, balance);
    }

    /**
     * 회원 포인트 잔액 캐시 삭제
     */
    public void deleteMemberBalance(Long memberNumber) {
        String key = BALANCE_KEY_PREFIX + memberNumber;
        redisTemplate.delete(key);
        log.info("Redis에서 잔액 삭제: memberNumber={}", memberNumber);
    }
}