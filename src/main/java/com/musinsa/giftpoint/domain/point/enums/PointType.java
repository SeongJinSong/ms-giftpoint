package com.musinsa.giftpoint.domain.point.enums;

/**
 * 포인트 유형
 * - MANUAL: 관리자 수기 지급(우선 사용)
 * - EVENT: 이벤트성 지급(일반보다 우선)
 * - NORMAL: 일반 적립
 */
public enum PointType {
    MANUAL,
    EVENT,
    NORMAL
}


