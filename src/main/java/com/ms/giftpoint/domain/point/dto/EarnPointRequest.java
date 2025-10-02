package com.ms.giftpoint.domain.point.dto;

import com.ms.giftpoint.domain.point.enums.PointType;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 포인트 적립 요청 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EarnPointRequest {

    @NotNull(message = "회원번호는 필수입니다")
    @Positive(message = "회원번호는 양수여야 합니다")
    private Long memberNumber;

    @NotNull(message = "적립 금액은 필수입니다")
    @Min(value = 1, message = "적립 금액은 1원 이상이어야 합니다")
    private Long amount;

    @NotNull(message = "포인트 타입은 필수입니다")
    private PointType pointType;

    @NotNull(message = "만료일은 필수입니다")
    @Future(message = "만료일은 미래 날짜여야 합니다")
    private LocalDateTime expiredAt;

    private String orderId; // 주문번호 (선택사항)
}
