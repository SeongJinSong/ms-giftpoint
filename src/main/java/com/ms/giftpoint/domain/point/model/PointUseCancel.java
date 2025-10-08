package com.ms.giftpoint.domain.point.model;

/**
 * 포인트 사용 취소 도메인 모델 (Java Record)
 */
public record PointUseCancel(MemberNumber memberNumber, OrderId orderId, PointAmount amount) {
    public PointUseCancel {
        if (memberNumber == null) {
            throw new IllegalArgumentException("회원번호는 필수입니다");
        }
        if (orderId == null) {
            throw new IllegalArgumentException("주문번호는 필수입니다");
        }
        if (amount == null) {
            throw new IllegalArgumentException("취소 금액은 필수입니다");
        }
        if (amount.value() <= 0) {
            throw new IllegalArgumentException("사용 취소 금액은 1원 이상이어야 합니다: " + amount);
        }
    }

    public static PointUseCancel of(MemberNumber memberNumber, OrderId orderId, PointAmount amount) {
        return new PointUseCancel(memberNumber, orderId, amount);
    }
}
