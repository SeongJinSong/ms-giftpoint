package com.ms.giftpoint.api.point.controller;

import com.ms.giftpoint.domain.point.service.PointBatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 포인트 배치 작업 수동 실행 컨트롤러
 * - 개발/테스트 목적으로 배치를 즉시 실행할 수 있는 API 제공
 */
@Slf4j
@RestController
@RequestMapping("/api/points/batch")
@RequiredArgsConstructor
public class PointBatchController {

    private final PointBatchService pointBatchService;

    /**
     * 데이터 정합성 체크 배치 수동 실행
     */
    @PostMapping("/check-integrity")
    public ResponseEntity<Map<String, String>> checkDataIntegrity() {
        log.info("데이터 정합성 체크 배치 수동 실행 요청");
        
        try {
            pointBatchService.checkDataIntegrity();
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "데이터 정합성 체크가 완료되었습니다. 로그를 확인하세요."
            ));
        } catch (Exception e) {
            log.error("데이터 정합성 체크 실패", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "status", "error",
                "message", "데이터 정합성 체크 실패: " + e.getMessage()
            ));
        }
    }

    /**
     * PointInstance 정합성 체크 배치 수동 실행
     */
    @PostMapping("/check-point-instance")
    public ResponseEntity<Map<String, String>> checkPointInstanceIntegrity() {
        log.info("PointInstance 정합성 체크 배치 수동 실행 요청");
        
        try {
            pointBatchService.checkPointInstanceIntegrity();
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "PointInstance 정합성 체크가 완료되었습니다. 로그를 확인하세요."
            ));
        } catch (Exception e) {
            log.error("PointInstance 정합성 체크 실패", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "status", "error",
                "message", "PointInstance 정합성 체크 실패: " + e.getMessage()
            ));
        }
    }

    /**
     * 만료된 포인트 정리 배치 수동 실행
     * - 이미 사용 불가능한 만료 포인트를 정리
     * - point_instance.point_balance를 0으로 설정
     * - member_point.point_balance 차감
     * - point_tx_history에 EXPIRED 기록
     */
    @PostMapping("/cleanup-expired")
    public ResponseEntity<Map<String, String>> cleanupExpiredPoints() {
        log.info("만료된 포인트 정리 배치 수동 실행 요청");
        
        try {
            pointBatchService.runCleanupExpiredPointsManually();
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "만료된 포인트 정리가 완료되었습니다. 로그를 확인하세요."
            ));
        } catch (Exception e) {
            log.error("만료된 포인트 정리 실패", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "status", "error",
                "message", "만료된 포인트 정리 실패: " + e.getMessage()
            ));
        }
    }
}

