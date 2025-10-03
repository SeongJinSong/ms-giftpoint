package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.dto.MemberPointResponse;
import com.ms.giftpoint.domain.point.dto.MemberPointUpdateRequest;
import com.ms.giftpoint.domain.point.entity.MemberPoint;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 회원별 포인트 관리 서비스
 * - 회원별 최대 보유 포인트 조회/변경
 * - 포인트 잔액 조회
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberPointService {

    private final MemberPointRepository memberPointRepository;

    /**
     * 모든 회원 포인트 조회
     */
    public List<MemberPointResponse> getAllMemberPoints() {
        log.info("모든 회원 포인트 조회");
        return memberPointRepository.findAll()
                .stream()
                .map(MemberPointResponse::from)
                .toList();
    }

    /**
     * 특정 회원 포인트 조회 (캐싱 없음 - 실시간 잔액 조회)
     */
    public MemberPointResponse getMemberPoint(Long memberNumber) {
        log.info("회원 포인트 조회: {}", memberNumber);
        return memberPointRepository.findById(memberNumber)
                .map(MemberPointResponse::from)
                .orElseThrow(() -> new IllegalArgumentException("회원 포인트 정보를 찾을 수 없습니다: " + memberNumber));
    }

    /**
     * 회원 포인트 한도 변경
     */
    @Transactional
    @CacheEvict(value = "memberPointMax", key = "#request.memberNumber")
    public MemberPointResponse updateMemberPointLimit(MemberPointUpdateRequest request) {
        log.info("회원 포인트 한도 변경: 회원번호={}, 최대한도={}", 
                request.getMemberNumber(), request.getPointMax());
        
        // 현재 잔액이 새로운 한도를 초과하는지 확인
        MemberPoint memberPoint = memberPointRepository.findById(request.getMemberNumber())
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다: " + request.getMemberNumber()));
        
        if (memberPoint.getPointBalance() > request.getPointMax()) {
            throw new IllegalArgumentException(
                    String.format("현재 잔액(%d)이 새로운 한도(%d)를 초과합니다. 먼저 포인트를 사용하거나 적립을 취소해주세요.", 
                            memberPoint.getPointBalance(), request.getPointMax()));
        }
        
        // 포인트 한도 업데이트
        memberPoint.setMaxPointBalance(request.getPointMax());
        MemberPoint savedMemberPoint = memberPointRepository.save(memberPoint);
        
        log.info("회원 포인트 한도 변경 완료: 회원번호={}, 최대한도={}", 
                request.getMemberNumber(), request.getPointMax());
        
        return MemberPointResponse.from(savedMemberPoint);
    }

    /**
     * 회원 포인트 잔액 조회 (캐싱 없음 - 실시간 잔액 조회)
     */
    public Optional<Long> getMemberPointBalance(Long memberNumber) {
        log.info("회원 포인트 잔액 조회: {}", memberNumber);
        return memberPointRepository.findById(memberNumber)
                .map(MemberPoint::getPointBalance);
    }

    /**
     * 회원 포인트 한도 조회 (캐싱 적용 - 자주 변경되지 않음)
     */
    @Cacheable(value = "memberPointMax", key = "#memberNumber")
    public Long getMemberPointMax(Long memberNumber) {
        log.info("회원 포인트 한도 조회: {}", memberNumber);
        return memberPointRepository.findById(memberNumber)
                .map(MemberPoint::getMaxPointBalance)
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다: " + memberNumber));
    }
}
