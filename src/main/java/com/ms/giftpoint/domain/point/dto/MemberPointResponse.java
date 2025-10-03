package com.ms.giftpoint.domain.point.dto;

import com.ms.giftpoint.domain.point.entity.MemberPoint;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 회원 포인트 조회 응답 DTO
 */
@Getter
@Builder
public class MemberPointResponse {
    
    private Long memberNumber;
    private Long pointBalance;
    private Long pointMax;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static MemberPointResponse from(MemberPoint memberPoint) {
        return MemberPointResponse.builder()
                .memberNumber(memberPoint.getMemberNumber())
                .pointBalance(memberPoint.getPointBalance())
                .pointMax(memberPoint.getMaxPointBalance())
                .createdAt(memberPoint.getCreatedAt())
                .updatedAt(memberPoint.getUpdatedAt())
                .build();
    }
}
