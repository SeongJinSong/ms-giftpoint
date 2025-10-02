package com.ms.giftpoint.domain.point.controller;

import com.ms.giftpoint.domain.point.dto.EarnCancelRequest;
import com.ms.giftpoint.domain.point.dto.EarnCancelResponse;
import com.ms.giftpoint.domain.point.dto.EarnPointRequest;
import com.ms.giftpoint.domain.point.dto.EarnPointResponse;
import com.ms.giftpoint.domain.point.service.PointService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 포인트 컨트롤러
 */
@Slf4j
@RestController
@RequestMapping("/api/points")
@RequiredArgsConstructor
public class PointController {

    private final PointService pointService;

    /**
     * 포인트 적립
     */
    @PostMapping("/earn")
    public ResponseEntity<EarnPointResponse> earnPoint(@Valid @RequestBody EarnPointRequest request) {
        log.info("포인트 적립 API 호출: {}", request);
        
        EarnPointResponse response = pointService.earnPoint(request);
        
        return ResponseEntity.ok(response);
    }

    /**
     * 포인트 적립 취소
     */
    @PostMapping("/earn/cancel")
    public ResponseEntity<EarnCancelResponse> earnCancel(@Valid @RequestBody EarnCancelRequest request) {
        log.info("포인트 적립 취소 API 호출: {}", request);
        
        EarnCancelResponse response = pointService.earnCancel(request);
        
        return ResponseEntity.ok(response);
    }
}
