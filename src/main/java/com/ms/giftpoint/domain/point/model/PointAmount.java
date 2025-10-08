package com.ms.giftpoint.domain.point.model;

/**
 * 포인트 금액 Value Object (Java Record)
 */
public record PointAmount(Long value) {
    public PointAmount {
        if (value == null || value < 0) {
            throw new IllegalArgumentException("포인트 금액은 0 이상이어야 합니다: " + value);
        }
    }

    public static PointAmount of(Long value) {
        return new PointAmount(value);
    }

    public PointAmount add(PointAmount other) {
        return new PointAmount(this.value + other.value);
    }

    public PointAmount subtract(PointAmount other) {
        if (this.value < other.value) {
            throw new IllegalArgumentException("포인트 금액이 부족합니다: " + this.value + " < " + other.value);
        }
        return new PointAmount(this.value - other.value);
    }

    public boolean isGreaterThan(PointAmount other) {
        return this.value > other.value;
    }

    public boolean isLessThan(PointAmount other) {
        return this.value < other.value;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
