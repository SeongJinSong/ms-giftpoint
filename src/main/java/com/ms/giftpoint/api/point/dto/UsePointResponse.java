package com.ms.giftpoint.api.point.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.SequencedCollection;

/**
 * 포인트 사용 응답 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsePointResponse {

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsedPointDetail {
        private Long pointNo; // 사용된 포인트 번호
        private Long usedAmount; // 해당 포인트에서 사용한 금액
    }

    private Long memberNumber; // 회원 번호
    private String orderId; // 주문 번호
    private Long totalUsedAmount; // 총 사용 금액
    private Long totalBalance; // 사용 후 총 잔액
    private SequencedCollection<UsedPointDetail> usedPoints; // 사용된 포인트 상세 목록
    private LocalDateTime usedAt; // 사용 일시
}

