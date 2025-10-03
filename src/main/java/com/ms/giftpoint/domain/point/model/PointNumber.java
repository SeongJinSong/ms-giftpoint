package com.ms.giftpoint.domain.point.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * 포인트 번호 Value Object
 */
@Getter
@EqualsAndHashCode
public class PointNumber {
    
    private final Long value;
    
    public PointNumber(Long value) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("포인트 번호는 양수여야 합니다: " + value);
        }
        this.value = value;
    }
    
    public static PointNumber of(Long value) {
        return new PointNumber(value);
    }
    
    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
