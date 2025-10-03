package com.ms.giftpoint.domain.point.controller;

import com.ms.giftpoint.domain.point.dto.MemberPointResponse;
import com.ms.giftpoint.domain.point.dto.MemberPointUpdateRequest;
import com.ms.giftpoint.domain.point.service.MemberPointService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * 회원별 포인트 관리 컨트롤러
 * - 회원별 최대 보유 포인트 조회/변경
 * - 포인트 잔액 조회
 */
@Slf4j
@RestController
@RequestMapping("/api/points/members")
@RequiredArgsConstructor
public class MemberPointController {

    private final MemberPointService memberPointService;

    /**
     * 모든 회원 포인트 조회
     */
    @GetMapping("/points")
    public ResponseEntity<List<MemberPointResponse>> getAllMemberPoints() {
        log.info("모든 회원 포인트 조회 API 호출");
        
        List<MemberPointResponse> points = memberPointService.getAllMemberPoints();
        
        return ResponseEntity.ok(points);
    }

    /**
     * 특정 회원 포인트 조회
     */
    @GetMapping("/{memberNumber}/point")
    public ResponseEntity<MemberPointResponse> getMemberPoint(@PathVariable Long memberNumber) {
        log.info("회원 포인트 조회 API 호출: {}", memberNumber);
        
        Optional<MemberPointResponse> point = memberPointService.getMemberPoint(memberNumber);
        
        if (point.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        return ResponseEntity.ok(point.get());
    }

    /**
     * 회원 포인트 한도 변경
     */
    @PutMapping("/{memberNumber}/point/limit")
    public ResponseEntity<MemberPointResponse> updateMemberPointLimit(
            @PathVariable Long memberNumber,
            @Valid @RequestBody MemberPointUpdateRequest request) {
        log.info("회원 포인트 한도 변경 API 호출: 회원번호={}, 최대한도={}", 
                memberNumber, request.getPointMax());
        
        // 경로 변수와 요청 본문의 회원번호 일치 확인
        if (!memberNumber.equals(request.getMemberNumber())) {
            return ResponseEntity.badRequest().build();
        }
        
        try {
            MemberPointResponse response = memberPointService.updateMemberPointLimit(request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * 회원 포인트 잔액 조회 (간단한 정보만)
     */
    @GetMapping("/{memberNumber}/point/amount")
    public ResponseEntity<Long> getMemberPointBalance(@PathVariable Long memberNumber) {
        log.info("회원 포인트 잔액 조회 API 호출: {}", memberNumber);
        
        Optional<Long> balance = memberPointService.getMemberPointBalance(memberNumber);
        
        if (balance.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        return ResponseEntity.ok(balance.get());
    }

    /**
     * 회원 포인트 한도 조회
     */
    @GetMapping("/{memberNumber}/point/limit")
    public ResponseEntity<Long> getMemberPointMax(@PathVariable Long memberNumber) {
        log.info("회원 포인트 한도 조회 API 호출: {}", memberNumber);
        
        Optional<Long> pointMax = memberPointService.getMemberPointMax(memberNumber);
        
        if (pointMax.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        return ResponseEntity.ok(pointMax.get());
    }
}
