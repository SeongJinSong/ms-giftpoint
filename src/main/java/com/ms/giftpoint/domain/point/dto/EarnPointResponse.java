package com.ms.giftpoint.domain.point.dto;

import com.ms.giftpoint.domain.point.enums.PointType;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 포인트 적립 응답 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EarnPointResponse {

    private Long pointNo;
    private Long memberNumber;
    private Long amount;
    private PointType pointType;
    private LocalDateTime expiredAt;
    private String orderId;
    private Long totalBalance;
    private LocalDateTime createdAt;
}
