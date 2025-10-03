package com.ms.giftpoint.domain.point.dto;

import com.ms.giftpoint.domain.point.entity.PointConfig;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 설정 조회 응답 DTO
 */
@Getter
@Builder
public class ConfigResponse {
    private String configKey;
    private String configValue;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ConfigResponse from(PointConfig config) {
        return ConfigResponse.builder()
                .configKey(config.getConfigKey().name())
                .configValue(config.getConfigValue())
                .description(config.getDescription())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }
}
