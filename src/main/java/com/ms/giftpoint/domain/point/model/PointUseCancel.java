package com.ms.giftpoint.domain.point.model;

import lombok.Getter;

/**
 * 포인트 사용 취소 도메인 모델
 */
@Getter
public class PointUseCancel {
    
    private final MemberNumber memberNumber;
    private final OrderId orderId;
    private final PointAmount amount;
    
    public PointUseCancel(MemberNumber memberNumber, OrderId orderId, PointAmount amount) {
        if (memberNumber == null) {
            throw new IllegalArgumentException("회원번호는 필수입니다");
        }
        if (orderId == null) {
            throw new IllegalArgumentException("주문번호는 필수입니다");
        }
        if (amount == null) {
            throw new IllegalArgumentException("취소 금액은 필수입니다");
        }
        if (amount.getValue() <= 0) {
            throw new IllegalArgumentException("취소 금액은 1원 이상이어야 합니다");
        }
        
        this.memberNumber = memberNumber;
        this.orderId = orderId;
        this.amount = amount;
    }
    
    public static PointUseCancel of(MemberNumber memberNumber, OrderId orderId, PointAmount amount) {
        return new PointUseCancel(memberNumber, orderId, amount);
    }
}
