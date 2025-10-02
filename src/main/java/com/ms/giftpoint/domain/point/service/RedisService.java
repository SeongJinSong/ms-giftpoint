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
}