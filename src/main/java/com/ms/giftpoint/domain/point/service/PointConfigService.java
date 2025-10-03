package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.entity.PointConfig;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.repository.PointConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 포인트 설정 관리 서비스
 * - 설정 조회/변경
 * - Redis 캐시 무효화
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PointConfigService {

    private final PointConfigRepository pointConfigRepository;
    private final RedisService redisService;

    /**
     * 모든 설정 조회
     */
    public List<PointConfig> getAllConfigs() {
        log.info("모든 포인트 설정 조회");
        return pointConfigRepository.findAll();
    }

    /**
     * 설정을 Map 형태로 조회
     */
    public Map<ConfigKey, String> getAllConfigsAsMap() {
        log.info("포인트 설정을 Map 형태로 조회");
        return pointConfigRepository.findAll()
                .stream()
                .collect(Collectors.toMap(
                        PointConfig::getConfigKey,
                        PointConfig::getConfigValue
                ));
    }

    /**
     * 특정 설정 조회 (캐시 사용)
     */
    @Cacheable(value = "pointConfig", key = "#configKey")
    public String getConfigValue(ConfigKey configKey) {
        log.info("포인트 설정 조회: {}", configKey);
        return pointConfigRepository.findById(configKey)
                .map(PointConfig::getConfigValue)
                .orElseThrow(() -> new IllegalArgumentException("설정을 찾을 수 없습니다: " + configKey));
    }

    /**
     * 설정 변경
     */
    @Transactional
    @CacheEvict(value = "pointConfig", key = "#configKey")
    public PointConfig updateConfig(ConfigKey configKey, String newValue) {
        log.info("포인트 설정 변경: {} = {}", configKey, newValue);
        
        // 설정값 검증
        validateConfigValue(configKey, newValue);
        
        // 설정 조회 및 업데이트
        PointConfig config = pointConfigRepository.findById(configKey)
                .orElseThrow(() -> new IllegalArgumentException("설정을 찾을 수 없습니다: " + configKey));
        
        config.setConfigValue(newValue);
        PointConfig savedConfig = pointConfigRepository.save(config);
        
        // Redis 캐시 무효화
        redisService.evictConfigCache(configKey.name());
        
        log.info("포인트 설정 변경 완료: {} = {}", configKey, newValue);
        return savedConfig;
    }

    /**
     * 설정값 검증
     */
    private void validateConfigValue(ConfigKey configKey, String value) {
        try {
            long longValue = Long.parseLong(value);
            
            switch (configKey) {
                case MIN_EARN_PER_TX:
                    if (longValue < 1) {
                        throw new IllegalArgumentException("최소 적립 포인트는 1 이상이어야 합니다");
                    }
                    break;
                case MAX_EARN_PER_TX:
                    if (longValue < 1 || longValue > 100000) {
                        throw new IllegalArgumentException("최대 적립 포인트는 1 이상 100,000 이하여야 합니다");
                    }
                    break;
                case MIN_EXPIRE_DAYS:
                    if (longValue < 1) {
                        throw new IllegalArgumentException("최소 만료일은 1일 이상이어야 합니다");
                    }
                    break;
                case MAX_EXPIRE_DAYS:
                    if (longValue < 1 || longValue > 1825) { // 5년 = 1825일
                        throw new IllegalArgumentException("최대 만료일은 1일 이상 1,825일(5년) 이하여야 합니다");
                    }
                    break;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("설정값은 숫자여야 합니다: " + value);
        }
    }

    /**
     * 모든 설정 캐시 무효화
     */
    @CacheEvict(value = "pointConfig", allEntries = true)
    public void evictAllConfigCache() {
        log.info("모든 포인트 설정 캐시 무효화");
        redisService.evictAllConfigCache();
    }
}
