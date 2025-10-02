package com.musinsa.giftpoint.domain.point;

import com.musinsa.giftpoint.domain.common.BaseTimeEntity;
import com.musinsa.giftpoint.domain.point.enums.ConfigKey;
import jakarta.persistence.*;
import lombok.*;

/**
 * 운영 설정(Key-Value)
 * - 하드코딩 없이 변경 가능
 */
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "point_config")
public class PointConfig extends BaseTimeEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "config_key", nullable = false, length = 64)
    private ConfigKey configKey;

    @Column(name = "config_value", nullable = false, length = 128)
    private String configValue;

    @Column(name = "description", length = 255)
    private String description;

    public ConfigKey getConfigKey() { return configKey; }
    public String getConfigValue() { return configValue; }
    public String getDescription() { return description; }

    public void setValue(String newValue) { this.configValue = newValue; }
}


