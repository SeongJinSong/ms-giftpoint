package com.ms.giftpoint.domain.point.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 회원 포인트 한도 변경 요청 DTO
 */
@Getter
@Setter
@NoArgsConstructor
public class MemberPointUpdateRequest {
    
    @NotNull(message = "회원번호는 필수입니다")
    private Long memberNumber;
    
    @NotNull(message = "최대 보유 포인트는 필수입니다")
    @Min(value = 0, message = "최대 보유 포인트는 0 이상이어야 합니다")
    private Long pointMax;
}
