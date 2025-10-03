package com.ms.giftpoint.domain.point.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * 회원번호 Value Object
 */
@Getter
@EqualsAndHashCode
public class MemberNumber {
    
    private final Long value;
    
    public MemberNumber(Long value) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("회원번호는 양수여야 합니다: " + value);
        }
        this.value = value;
    }
    
    public static MemberNumber of(Long value) {
        return new MemberNumber(value);
    }
    
    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
