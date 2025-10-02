package com.musinsa.giftpoint.domain.point;

import com.musinsa.giftpoint.domain.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;

/**
 * 사용자별 총 포인트 잔액 집계 테이블
 */
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "point_balance")
public class PointBalance extends BaseTimeEntity {

    // 회원 번호 (PK: mem_no)
    @Id
    @Column(name = "mem_no", nullable = false)
    private Long memberNumber;

    // 개인별 최대 보유 금액
    @Column(name = "point_max", nullable = false)
    private Long maxPointBalance;

    // 총 보유 포인트 잔액
    @Column(name = "point_balance", nullable = false)
    private Long pointBalance;

    public void increaseBalance(long amount) { this.pointBalance += amount; }
    public void decreaseBalance(long amount) { this.pointBalance -= amount; }
}


