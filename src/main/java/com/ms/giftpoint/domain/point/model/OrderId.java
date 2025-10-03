package com.ms.giftpoint.domain.point.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * 주문번호 Value Object
 */
@Getter
@EqualsAndHashCode
public class OrderId {
    
    private final String value;
    
    public OrderId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("주문번호는 필수입니다: " + value);
        }
        this.value = value.trim();
    }
    
    public static OrderId of(String value) {
        return new OrderId(value);
    }
    
    @Override
    public String toString() {
        return value;
    }
}
