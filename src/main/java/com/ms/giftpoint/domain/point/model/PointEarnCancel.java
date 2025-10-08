package com.ms.giftpoint.domain.point.model;

/**
 * 포인트 적립 취소 도메인 모델 (Java Record)
 */
public record PointEarnCancel(MemberNumber memberNumber, PointNumber pointNumber) {
    public PointEarnCancel {
        if (memberNumber == null) {
            throw new IllegalArgumentException("회원번호는 필수입니다");
        }
        if (pointNumber == null) {
            throw new IllegalArgumentException("포인트 번호는 필수입니다");
        }
    }

    public static PointEarnCancel of(MemberNumber memberNumber, PointNumber pointNumber) {
        return new PointEarnCancel(memberNumber, pointNumber);
    }
}
