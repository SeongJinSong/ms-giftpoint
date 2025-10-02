package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.repository.PointConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/**
 * 설정값 조회 서비스
 * - Redis에 String 값만 캐싱
 * - 타입 변환은 호출하는 쪽에서 처리
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigService {

    private final PointConfigRepository pointConfigRepository;

    /**
     * 설정값 조회 (String) - Redis에 String으로 캐싱
     */
    @Cacheable(value = "config", key = "#key.name()")
    public String getConfigValue(ConfigKey key) {
        log.debug("설정값 DB 조회: {}", key);
        return pointConfigRepository.findById(key)
                .orElseThrow(() -> new IllegalStateException("설정이 없습니다: " + key))
                .getConfigValue();
    }
}
