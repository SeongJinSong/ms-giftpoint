package com.ms.giftpoint.domain.point.entity;

import com.ms.giftpoint.global.common.BaseTimeEntity;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Comment;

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
@Comment("포인트 운영 설정 테이블")
public class PointConfig extends BaseTimeEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "config_key", nullable = false, length = 64)
    @Comment("설정 키")
    private ConfigKey configKey;

    @Column(name = "config_value", nullable = false, length = 128)
    @Comment("설정 값")
    private String configValue;

    @Column(name = "description", length = 255)
    @Comment("설명")
    private String description;
}


