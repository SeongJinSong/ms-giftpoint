package com.ms.giftpoint.domain.point.entity;

import com.ms.giftpoint.global.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;

/**
 * 회원별 포인트 설정 엔티티
 * - 회원별 최대 보유 가능 금액만 관리
 * - 실제 잔액은 point_instance에서 실시간 계산하고 Redis에 캐싱
 */
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "member_point")
public class MemberPoint extends BaseTimeEntity {

    // 회원 번호 (PK: mem_no)
    @Id
    @Column(name = "mem_no", nullable = false)
    private Long memberNumber;

    // 개인별 최대 보유 금액
    @Column(name = "point_max", nullable = false)
    private Long maxPointBalance;
    
    // pointBalance 제거: Redis에서 캐싱하고, 없으면 point_instance에서 실시간 계산
}
