package com.ms.giftpoint.domain.point.model;

import lombok.Getter;

/**
 * 포인트 적립 취소 도메인 모델
 */
@Getter
public class PointEarnCancel {
    
    private final MemberNumber memberNumber;
    private final PointNumber pointNumber;
    
    public PointEarnCancel(MemberNumber memberNumber, PointNumber pointNumber) {
        if (memberNumber == null) {
            throw new IllegalArgumentException("회원번호는 필수입니다");
        }
        if (pointNumber == null) {
            throw new IllegalArgumentException("포인트 번호는 필수입니다");
        }
        
        this.memberNumber = memberNumber;
        this.pointNumber = pointNumber;
    }
    
    public static PointEarnCancel of(MemberNumber memberNumber, PointNumber pointNumber) {
        return new PointEarnCancel(memberNumber, pointNumber);
    }
}
