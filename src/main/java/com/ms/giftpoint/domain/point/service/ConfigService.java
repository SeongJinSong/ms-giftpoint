package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.entity.PointConfig;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.repository.PointConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/**
 * 설정값 서비스 (Redis 캐시 적용)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigService {

    private final PointConfigRepository pointConfigRepository;

    /**
     * 설정값 조회 (String)
     */
    @Cacheable(value = "config", key = "#key.name()")
    public String getConfigValue(ConfigKey key) {
        log.debug("설정값 DB 조회: {}", key);
        return pointConfigRepository.findById(key)
                .orElseThrow(() -> new IllegalStateException("설정이 없습니다: " + key))
                .getConfigValue();
    }

    /**
     * 설정값을 Long으로 조회
     */
    @Cacheable(value = "config", key = "#key.name() + '_long'")
    public Long getConfigValueAsLong(ConfigKey key) {
        String value = getConfigValue(key);
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("설정값이 숫자가 아닙니다: " + key + " = " + value);
        }
    }

    /**
     * 설정값을 Integer로 조회
     */
    @Cacheable(value = "config", key = "#key.name() + '_int'")
    public Integer getConfigValueAsInteger(ConfigKey key) {
        String value = getConfigValue(key);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("설정값이 숫자가 아닙니다: " + key + " = " + value);
        }
    }
}
