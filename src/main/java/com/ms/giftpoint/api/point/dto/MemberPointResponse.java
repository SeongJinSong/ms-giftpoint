package com.ms.giftpoint.api.point.dto;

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

    /**
     * MemberPoint 엔티티로부터 응답 생성 (잔액 포함)
     * - pointBalance는 별도로 전달받음 (Redis 또는 DB에서 계산된 값)
     */
    public static MemberPointResponse from(MemberPoint memberPoint, Long pointBalance) {
        return MemberPointResponse.builder()
                .memberNumber(memberPoint.getMemberNumber())
                .pointBalance(pointBalance)
                .pointMax(memberPoint.getMaxPointBalance())
                .createdAt(memberPoint.getCreatedAt())
                .updatedAt(memberPoint.getUpdatedAt())
                .build();
    }
}
