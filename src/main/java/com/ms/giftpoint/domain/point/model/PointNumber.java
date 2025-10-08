package com.ms.giftpoint.domain.point.model;

/**
 * 포인트 번호 Value Object (Java Record)
 */
public record PointNumber(Long value) {
    public PointNumber {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("포인트 번호는 양수여야 합니다: " + value);
        }
    }

    public static PointNumber of(Long value) {
        return new PointNumber(value);
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
