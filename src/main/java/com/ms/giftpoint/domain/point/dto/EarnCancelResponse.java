package com.ms.giftpoint.domain.point.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * 포인트 적립 취소 응답 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EarnCancelResponse {
    
    private Long txNo;              // 거래번호
    private Long memberNumber;      // 회원번호
    private Long pointNo;           // 포인트번호
    private Long canceledAmount;    // 취소된 금액
    private Long totalBalance;      // 총 잔액
    private LocalDateTime canceledAt; // 취소 시각
}

