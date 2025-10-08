package com.ms.giftpoint.domain.point.model;

/**
 * 포인트 사용 도메인 모델 (Java Record)
 */
public record PointUse(MemberNumber memberNumber, OrderId orderId, PointAmount amount) {
    public PointUse {
        if (memberNumber == null) {
            throw new IllegalArgumentException("회원번호는 필수입니다");
        }
        if (orderId == null) {
            throw new IllegalArgumentException("주문번호는 필수입니다");
        }
        if (amount == null) {
            throw new IllegalArgumentException("사용 금액은 필수입니다");
        }
        if (amount.value() <= 0) {
            throw new IllegalArgumentException("사용 금액은 1원 이상이어야 합니다: " + amount);
        }
    }

    public static PointUse of(MemberNumber memberNumber, OrderId orderId, PointAmount amount) {
        return new PointUse(memberNumber, orderId, amount);
    }
}
