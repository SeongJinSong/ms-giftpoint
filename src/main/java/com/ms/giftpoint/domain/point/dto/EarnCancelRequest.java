package com.ms.giftpoint.domain.point.dto;

import com.ms.giftpoint.domain.point.model.MemberNumber;
import com.ms.giftpoint.domain.point.model.PointEarnCancel;
import com.ms.giftpoint.domain.point.model.PointNumber;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

/**
 * 포인트 적립 취소 요청 DTO
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EarnCancelRequest {

    @NotNull(message = "회원번호는 필수입니다")
    @Positive(message = "회원번호는 양수여야 합니다")
    private Long memberNumber;

    @NotNull(message = "포인트번호는 필수입니다")
    @Positive(message = "포인트번호는 양수여야 합니다")
    private Long pointNo;

    /**
     * 도메인 모델로 변환
     */
    public PointEarnCancel toDomainModel() {
        return PointEarnCancel.of(
                MemberNumber.of(memberNumber),
                PointNumber.of(pointNo)
        );
    }
}

