package com.ms.giftpoint.api.point.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.SequencedCollection;

/**
 * 포인트 사용 취소 응답 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UseCancelResponse {

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CanceledPointDetail {
        private Long pointNo; // 취소된 포인트 번호
        private Long canceledAmount; // 해당 포인트에서 취소한 금액
        private boolean isExpired; // 만료되어 신규 적립된 경우 true
    }

    private Long memberNumber; // 회원 번호
    private String orderId; // 주문 번호
    private Long totalCanceledAmount; // 총 취소 금액
    private Long totalBalance; // 취소 후 총 잔액
    private SequencedCollection<CanceledPointDetail> canceledPoints; // 취소된 포인트 상세 목록
    private LocalDateTime canceledAt; // 취소 일시
}

