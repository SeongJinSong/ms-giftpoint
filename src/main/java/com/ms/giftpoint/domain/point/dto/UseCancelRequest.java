package com.ms.giftpoint.domain.point.dto;

import com.ms.giftpoint.domain.point.model.MemberNumber;
import com.ms.giftpoint.domain.point.model.OrderId;
import com.ms.giftpoint.domain.point.model.PointAmount;
import com.ms.giftpoint.domain.point.model.PointUseCancel;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 포인트 사용 취소 요청 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UseCancelRequest {

    @NotNull(message = "회원번호는 필수입니다")
    @Positive(message = "회원번호는 양수여야 합니다")
    private Long memberNumber;

    @NotBlank(message = "주문번호는 필수입니다")
    private String orderId;

    @NotNull(message = "취소 금액은 필수입니다")
    @Min(value = 1, message = "취소 금액은 1원 이상이어야 합니다")
    private Long amount;

    /**
     * 도메인 모델로 변환
     */
    public PointUseCancel toDomainModel() {
        return PointUseCancel.of(
                MemberNumber.of(memberNumber),
                OrderId.of(orderId),
                PointAmount.of(amount)
        );
    }
}

