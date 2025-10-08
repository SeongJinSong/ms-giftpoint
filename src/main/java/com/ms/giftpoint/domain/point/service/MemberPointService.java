package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.api.point.dto.MemberPointResponse;
import com.ms.giftpoint.api.point.dto.MemberPointUpdateRequest;
import com.ms.giftpoint.domain.point.entity.MemberPointConfig;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import com.ms.giftpoint.domain.point.repository.PointInstanceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 회원별 포인트 관리 서비스
 * - 회원별 최대 보유 포인트 조회/변경
 * - 포인트 잔액 조회 (Redis 캐싱 + DB 실시간 계산)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberPointService {

    private final MemberPointRepository memberPointRepository;
    private final PointInstanceRepository pointInstanceRepository;
    private final RedisService redisService;

    /**
     * 모든 회원 포인트 조회
     */
    public List<MemberPointResponse> getAllMemberPoints() {
        log.info("모든 회원 포인트 조회");
        return memberPointRepository.findAll()
                .stream()
                .map(memberPoint -> {
                    Long balance = getMemberPointBalance(memberPoint.getMemberNumber());
                    return MemberPointResponse.from(memberPoint, balance);
                })
                .toList();
    }

    /**
     * 특정 회원 포인트 조회
     * - 잔액은 Redis에서 조회 (Cache-Aside)
     * - Redis 미스 시 DB에서 실시간 계산 후 Redis에 저장
     */
    public MemberPointResponse getMemberPoint(Long memberNumber) {
        log.info("회원 포인트 조회: {}", memberNumber);
        
        MemberPointConfig memberPointConfig = memberPointRepository.findById(memberNumber)
                .orElseThrow(() -> new IllegalArgumentException("회원 포인트 정보를 찾을 수 없습니다: " + memberNumber));
        
        // 잔액은 별도로 조회
        Long balance = getMemberPointBalance(memberNumber);
        
        return MemberPointResponse.from(memberPointConfig, balance);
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
        MemberPointConfig memberPointConfig = memberPointRepository.findById(request.getMemberNumber())
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다: " + request.getMemberNumber()));
        
        Long currentBalance = getMemberPointBalance(request.getMemberNumber());
        
        if (currentBalance > request.getPointMax()) {
            throw new IllegalArgumentException(
                    String.format("현재 잔액(%d)이 새로운 한도(%d)를 초과합니다. 먼저 포인트를 사용하거나 적립을 취소해주세요.", 
                            currentBalance, request.getPointMax()));
        }
        
        // 포인트 한도 업데이트
        memberPointConfig.setMaxPointBalance(request.getPointMax());
        MemberPointConfig savedMemberPointConfig = memberPointRepository.save(memberPointConfig);
        
        log.info("회원 포인트 한도 변경 완료: 회원번호={}, 최대한도={}", 
                request.getMemberNumber(), request.getPointMax());
        
        return MemberPointResponse.from(savedMemberPointConfig, currentBalance);
    }

    /**
     * 회원 포인트 잔액 조회
     * - Cache-Aside 패턴: Redis 먼저 확인 → 없으면 DB 계산 → Redis에 저장
     */
    public Long getMemberPointBalance(Long memberNumber) {
        log.debug("회원 포인트 잔액 조회: {}", memberNumber);
        
        // 1. Redis에서 먼저 조회
        Long cachedBalance = redisService.getMemberBalance(memberNumber);
        if (cachedBalance != null) {
            return cachedBalance;
        }
        
        // 2. Cache Miss: DB에서 실시간 계산
        Long actualBalance = pointInstanceRepository
                .sumAvailablePointBalanceByMemberNumber(memberNumber, LocalDateTime.now());
        
        // 3. Redis에 저장
        redisService.setMemberBalance(memberNumber, actualBalance);
        
        log.info("DB에서 잔액 계산 및 Redis에 저장: memberNumber={}, balance={}", memberNumber, actualBalance);
        
        return actualBalance;
    }

    /**
     * 회원 포인트 한도 조회 (캐싱 적용 - 자주 변경되지 않음)
     */
    @Cacheable(value = "memberPointMax", key = "#memberNumber")
    public Long getMemberPointMax(Long memberNumber) {
        log.info("회원 포인트 한도 조회: {}", memberNumber);
        return memberPointRepository.findById(memberNumber)
                .map(MemberPointConfig::getMaxPointBalance)
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다: " + memberNumber));
    }
}
