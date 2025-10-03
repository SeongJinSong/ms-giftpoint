package com.ms.giftpoint.domain.point.enums;

/**
 * 거래 타입
 * - EARN: 적립
 * - EARN_CANCEL: 적립 취소(해당 적립 건이 미사용이어야 함)
 * - USE: 사용(주문에서만, orderId 필수)
 * - USE_CANCEL: 사용 취소(부분/전체)
 * - EXPIRED: 만료(자동 처리)
 * - EXCEED_LIMIT: 개인별 최대 한도 초과로 인한 삭제
 */
public enum TxType {
    EARN,
    EARN_CANCEL,
    USE,
    USE_CANCEL,
    EXPIRED,
    EXCEED_LIMIT
}


