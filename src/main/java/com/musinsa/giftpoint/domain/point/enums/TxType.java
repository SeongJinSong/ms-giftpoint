package com.musinsa.giftpoint.domain.point.enums;

/**
 * 거래 타입
 * - EARN: 적립
 * - EARN_CANCEL: 적립 취소(해당 적립 건이 미사용이어야 함)
 * - USE: 사용(주문에서만, orderId 필수)
 * - USE_CANCEL: 사용 취소(부분/전체)
 */
public enum TxType {
    EARN,
    EARN_CANCEL,
    USE,
    USE_CANCEL
}


