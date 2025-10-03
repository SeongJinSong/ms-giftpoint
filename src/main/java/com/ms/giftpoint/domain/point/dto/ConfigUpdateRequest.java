package com.ms.giftpoint.domain.point.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 설정 변경 요청 DTO
 */
@Getter
@Setter
@NoArgsConstructor
public class ConfigUpdateRequest {
    
    @NotBlank(message = "설정값은 필수입니다")
    @Size(max = 128, message = "설정값은 128자 이하여야 합니다")
    private String configValue;
    
    @Size(max = 255, message = "설명은 255자 이하여야 합니다")
    private String description;
}
