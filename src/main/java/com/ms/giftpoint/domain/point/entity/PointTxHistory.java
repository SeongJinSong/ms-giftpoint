package com.ms.giftpoint.domain.point.entity;

import com.ms.giftpoint.global.common.BaseTimeEntity;
import com.ms.giftpoint.domain.point.enums.TxType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Comment;

/**
 * 포인트 거래 이력
 * - 적립/사용/취소 기록
 */
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "point_tx_history",
        indexes = {
                @Index(name = "idx_tx_history_mem", columnList = "mem_no, created_at DESC"),
                @Index(name = "idx_tx_history_point", columnList = "point_no"),
                @Index(name = "idx_tx_history_order_cover", columnList = "order_id, tx_type, tx_order DESC, point_no, amount"),
                @Index(name = "idx_tx_history_type", columnList = "tx_type, created_at DESC")
        })
@Comment("포인트 트랜잭션 이력 테이블")
public class PointTxHistory extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tx_no")
    @Comment("트랜잭션 번호")
    private Long txNo;

    @Column(name = "mem_no", nullable = false)
    @Comment("회원 번호")
    private Long memberNumber;

    @Column(name = "order_id", length = 50)
    @Comment("주문 번호 (USE/USE_CANCEL 필수)")
    private String orderId; // 주문번호 (USE/USE_CANCEL 필수)

    @Enumerated(EnumType.STRING)
    @Column(name = "tx_type", nullable = false, length = 20)
    @Comment("거래 유형")
    private TxType txType;

    // 사용/사용취소 순서 추적 (1원 단위 충족을 위한 정렬키)
    @Column(name = "tx_order")
    @Comment("사용 순서")
    private Integer txOrder;

    @Column(name = "point_no", nullable = false)
    @Comment("포인트 인스턴스 번호")
    private Long pointNo; // 관련 인스턴스 키

    @Column(name = "amount", nullable = false)
    @Comment("거래 금액")
    private Long amount;

    
}


