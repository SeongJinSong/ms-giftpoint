package com.ms.giftpoint.domain.point.model;

/**
 * 주문번호 Value Object (Java Record)
 */
public record OrderId(String value) {
    public OrderId {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("주문번호는 필수입니다: " + value);
        }
        value = value.trim();
    }

    public static OrderId of(String value) {
        return new OrderId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
