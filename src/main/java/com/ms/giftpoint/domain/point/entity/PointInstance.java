package com.ms.giftpoint.domain.point.entity;

import com.ms.giftpoint.global.common.BaseTimeEntity;
import com.ms.giftpoint.domain.point.enums.PointType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Comment;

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
                @Index(name = "idx_point_instance_use", columnList = "mem_no, point_type ASC, expired_at ASC, point_balance"),
                @Index(name = "idx_point_instance_expired", columnList = "expired_at, point_balance")
        })
@Comment("포인트 인스턴스 (적립 단위) 테이블")
public class PointInstance extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "point_no")
    @Comment("포인트 번호")
    private Long pointNo;

    @Column(name = "mem_no", nullable = false)
    @Comment("회원 번호")
    private Long memberNumber;

    @Column(name = "order_id")
    @Comment("주문 아이디")
    private String orderId; // 적립/사용과 연계된 주문 번호(있을 수 있음)

    @Enumerated(EnumType.STRING)
    @Column(name = "point_type", nullable = false, length = 20)
    @Comment("포인트 유형 (MANUAL/NORMAL)")
    private PointType pointType;

    @Column(name = "point_init_balance", nullable = false)
    @Comment("초기 적립 금액")
    private Long initialAmount;

    @Column(name = "point_balance", nullable = false)
    @Comment("현재 잔액")
    private Long pointBalance;

    @Column(name = "expired_at", nullable = false)
    @Comment("만료 일시")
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


