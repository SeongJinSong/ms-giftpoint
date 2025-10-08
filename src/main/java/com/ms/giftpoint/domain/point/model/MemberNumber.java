package com.ms.giftpoint.domain.point.model;

/**
 * 회원번호 Value Object (Java Record)
 */
public record MemberNumber(Long value) {
    public MemberNumber {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("회원번호는 양수여야 합니다: " + value);
        }
    }

    public static MemberNumber of(Long value) {
        return new MemberNumber(value);
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
