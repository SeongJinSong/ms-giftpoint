package com.musinsa.giftpoint.domain.point;

import com.musinsa.giftpoint.domain.common.BaseTimeEntity;
import com.musinsa.giftpoint.domain.point.enums.PointType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 포인트 인스턴스 (개별 적립 단위)
 * - 적립 단위로 생성, 만료일/유형/잔액을 보유
 */
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "point_instance",
        indexes = {
                @Index(name = "idx_point_instance_mem", columnList = "mem_no"),
                @Index(name = "idx_point_instance_order", columnList = "order_id"),
                @Index(name = "idx_point_instance_use", columnList = "mem_no, point_type DESC, expired_at ASC, point_balance"),
                @Index(name = "idx_point_instance_expired", columnList = "expired_at, point_balance")
        })
public class PointInstance extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "point_no")
    private Long pointNo;

    @Column(name = "mem_no", nullable = false)
    private Long memberNumber;

    @Column(name = "order_id")
    private String orderId; // 적립/사용과 연계된 주문 번호(있을 수 있음)

    @Enumerated(EnumType.STRING)
    @Column(name = "point_type", nullable = false, length = 20)
    private PointType pointType;

    @Column(name = "point_init_balance", nullable = false)
    private Long initialAmount;

    @Column(name = "point_balance", nullable = false)
    private Long pointBalance;

    @Column(name = "expired_at", nullable = false)
    private LocalDateTime expiredAt;

    public long consume(long amount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        long usable = Math.min(pointBalance, amount);
        this.pointBalance -= usable;
        return usable;
    }

    public void refund(long amount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        this.pointBalance += amount;
    }
}


