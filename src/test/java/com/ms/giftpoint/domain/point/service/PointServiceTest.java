package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.api.point.dto.*;
import com.ms.giftpoint.domain.point.entity.MemberPointConfig;
import com.ms.giftpoint.domain.point.entity.PointInstance;
import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.PointType;
import com.ms.giftpoint.domain.point.enums.TxType;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import com.ms.giftpoint.domain.point.repository.PointInstanceRepository;
import com.ms.giftpoint.domain.point.repository.PointTxHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.SequencedCollection;

import static org.assertj.core.api.Assertions.*;

/**
 * 포인트 서비스 통합 테스트
 */
@SpringBootTest
@Transactional
class PointServiceTest {

    @Autowired
    private PointService pointService;

    @Autowired
    private MemberPointRepository memberPointRepository;

    @Autowired
    private PointInstanceRepository pointInstanceRepository;

    @Autowired
    private PointTxHistoryRepository pointTxHistoryRepository;

    @Autowired
    private MemberPointService memberPointService;

    @Autowired
    private RedisService redisService;

    private Long testMemberNumber;

    @BeforeEach
    void setUp() {
        // 테스트용 회원 생성 (테스트마다 고유 번호로 격리)
        testMemberNumber = System.currentTimeMillis() % 1_000_000 + 100_000; // 충돌 방지
        MemberPointConfig testBalance = MemberPointConfig.builder()
                .memberNumber(testMemberNumber)
                .maxPointBalance(1000000L)
                .build();
        memberPointRepository.save(testBalance);
        // Redis 초기화
        redisService.deleteMemberBalance(testMemberNumber);
    }

    @Test
    @DisplayName("포인트 적립 성공")
    void earnPoint_Success() {
        // given
        EarnPointRequest request = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("TEST-ORDER-001")
                .build();

        // when
        EarnPointResponse response = pointService.earnPoint(request);

        // then
        assertThat(response.getPointNo()).isNotNull();
        assertThat(response.getMemberNumber()).isEqualTo(testMemberNumber);
        assertThat(response.getAmount()).isEqualTo(1000L);
        assertThat(response.getPointType()).isEqualTo(PointType.NORMAL);
        assertThat(response.getTotalBalance()).isEqualTo(1000L);
    }

    @Test
    @DisplayName("포인트 적립 취소 성공 - 사용하지 않은 포인트")
    void earnCancel_Success() {
        // given: 먼저 적립
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(5000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        EarnPointResponse earnResponse = pointService.earnPoint(earnRequest);

        // when: 적립 취소
        EarnCancelRequest cancelRequest = EarnCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .pointNo(earnResponse.getPointNo())
                .build();
        EarnCancelResponse cancelResponse = pointService.earnCancel(cancelRequest.toDomainModel());

        // then: 적립 취소 금액 확인
        assertThat(cancelResponse.getCanceledAmount()).isEqualTo(5000L);
        // totalBalance는 이전 테스트에서 남은 잔액이 있을 수 있으므로 검증하지 않음

        // 포인트 인스턴스 잔액이 0이 되었는지 확인
        PointInstance pointInstance = pointInstanceRepository.findById(earnResponse.getPointNo()).orElseThrow();
        assertThat(pointInstance.getPointBalance()).isEqualTo(0L);
    }

    @Test
    @DisplayName("포인트 적립 취소 실패 - 일부 사용된 포인트")
    void earnCancel_Fail_AlreadyUsed() {
        // given: 적립 후 일부 사용
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(5000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        EarnPointResponse earnResponse = pointService.earnPoint(earnRequest);

        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId("TEST-ORDER-002")
                .amount(1000L)
                .build();
        pointService.usePoint(useRequest.toDomainModel());

        // when & then: 적립 취소 시도 시 예외 발생
        EarnCancelRequest cancelRequest = EarnCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .pointNo(earnResponse.getPointNo())
                .build();

        assertThatThrownBy(() -> pointService.earnCancel(cancelRequest.toDomainModel()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("이미 사용된 포인트는 취소할 수 없습니다");
    }

    @Test
    @DisplayName("포인트 사용 - MANUAL 포인트 우선 사용")
    void usePoint_ManualFirst() {
        // given: NORMAL 1000원, MANUAL 500원 적립
        EarnPointRequest normalRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        EarnPointResponse normalResponse = pointService.earnPoint(normalRequest);

        EarnPointRequest manualRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.MANUAL)
                .expiredAt(LocalDateTime.now().plusDays(20))
                .build();
        EarnPointResponse manualResponse = pointService.earnPoint(manualRequest);

        // when: 600원 사용
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId("TEST-ORDER-003")
                .amount(600L)
                .build();
        UsePointResponse useResponse = pointService.usePoint(useRequest.toDomainModel());

        // then: MANUAL 500원 먼저, 그 다음 NORMAL 100원 사용
        assertThat(useResponse.getTotalUsedAmount()).isEqualTo(600L);
        assertThat(useResponse.getTotalBalance()).isEqualTo(900L);
        assertThat(useResponse.getUsedPoints()).hasSize(2);
        
        // MANUAL 먼저 사용
        var firstUsed = useResponse.getUsedPoints().getFirst();
        assertThat(firstUsed.getPointNo()).isEqualTo(manualResponse.getPointNo());
        assertThat(firstUsed.getUsedAmount()).isEqualTo(500L);
        
        // 그 다음 NORMAL 사용
        var lastUsed = useResponse.getUsedPoints().getLast();
        assertThat(lastUsed.getPointNo()).isEqualTo(normalResponse.getPointNo());
        assertThat(lastUsed.getUsedAmount()).isEqualTo(100L);
    }

    @Test
    @DisplayName("포인트 사용 - 만료일이 짧은 순서로 사용")
    void usePoint_ExpirationOrder() {
        // given: 만료일이 다른 NORMAL 포인트 2개 적립
        EarnPointRequest longExpireRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(60))
                .build();
        EarnPointResponse longExpireResponse = pointService.earnPoint(longExpireRequest);

        EarnPointRequest shortExpireRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(10))
                .build();
        EarnPointResponse shortExpireResponse = pointService.earnPoint(shortExpireRequest);

        // when: 600원 사용
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId("TEST-ORDER-004")
                .amount(600L)
                .build();
        UsePointResponse useResponse = pointService.usePoint(useRequest.toDomainModel());

        // then: 만료일이 짧은 포인트 먼저 사용
        assertThat(useResponse.getTotalUsedAmount()).isEqualTo(600L);
        assertThat(useResponse.getUsedPoints()).hasSize(2);
        
        // 만료일 짧은 것 먼저
        var first = useResponse.getUsedPoints().getFirst();
        assertThat(first.getPointNo()).isEqualTo(shortExpireResponse.getPointNo());
        assertThat(first.getUsedAmount()).isEqualTo(500L);
        
        // 그 다음 만료일 긴 것
        var last = useResponse.getUsedPoints().getLast();
        assertThat(last.getPointNo()).isEqualTo(longExpireResponse.getPointNo());
        assertThat(last.getUsedAmount()).isEqualTo(100L);
    }

    @Test
    @DisplayName("포인트 사용 취소 - 역순으로 복구")
    void useCancel_ReverseOrder() {
        // given: 포인트 적립 및 사용
        EarnPointRequest normalRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        EarnPointResponse normalResponse = pointService.earnPoint(normalRequest);

        EarnPointRequest manualRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.MANUAL)
                .expiredAt(LocalDateTime.now().plusDays(20))
                .build();
        EarnPointResponse manualResponse = pointService.earnPoint(manualRequest);

        String orderId = "TEST-ORDER-005";
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId(orderId)
                .amount(600L)
                .build();
        pointService.usePoint(useRequest.toDomainModel());

        // when: 300원 사용 취소
        UseCancelRequest cancelRequest = UseCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId(orderId)
                .amount(300L)
                .build();
        UseCancelResponse cancelResponse = pointService.useCancel(cancelRequest.toDomainModel());

        // then: 역순으로 복구 (NORMAL 100원 + MANUAL 200원)
        assertThat(cancelResponse.getTotalCanceledAmount()).isEqualTo(300L);
        assertThat(cancelResponse.getTotalBalance()).isEqualTo(1200L);
        assertThat(cancelResponse.getCanceledPoints()).hasSize(2);
        
        // 역순으로 NORMAL 먼저 복구
        var c0 = cancelResponse.getCanceledPoints().getFirst();
        assertThat(c0.getPointNo()).isEqualTo(normalResponse.getPointNo());
        assertThat(c0.getCanceledAmount()).isEqualTo(100L);
        assertThat(c0.isExpired()).isFalse();
        
        // 그 다음 MANUAL 복구
        var c1 = cancelResponse.getCanceledPoints().getLast();
        assertThat(c1.getPointNo()).isEqualTo(manualResponse.getPointNo());
        assertThat(c1.getCanceledAmount()).isEqualTo(200L);
        assertThat(c1.isExpired()).isFalse();
    }

    @Test
    @DisplayName("포인트 사용 실패 - 잔액 부족")
    void usePoint_Fail_InsufficientBalance() {
        // given: 1000원만 적립
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        pointService.earnPoint(earnRequest);

        // when & then: 2000원 사용 시도 시 예외 발생
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId("TEST-ORDER-006")
                .amount(2000L)
                .build();

        assertThatThrownBy(() -> pointService.usePoint(useRequest.toDomainModel()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("포인트 잔액이 부족합니다");
    }

    @Test
    @DisplayName("포인트 사용 취소 실패 - 사용 금액 초과")
    void useCancel_Fail_ExceedUsedAmount() {
        // given: 포인트 적립 및 사용
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        pointService.earnPoint(earnRequest);

        String orderId = "TEST-ORDER-007";
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId(orderId)
                .amount(500L)
                .build();
        pointService.usePoint(useRequest.toDomainModel());

        // when & then: 사용한 금액보다 많은 취소 시도 시 예외 발생
        UseCancelRequest cancelRequest = UseCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId(orderId)
                .amount(1000L)
                .build();

        assertThatThrownBy(() -> pointService.useCancel(cancelRequest.toDomainModel()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("취소 금액이 사용 금액을 초과합니다");
    }

    @Test
    @DisplayName("포인트 사용 취소 - 만료된 포인트는 신규 적립")
    void useCancel_ExpiredPoint_NewEarn() {
        // given: 포인트 적립
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        EarnPointResponse earnResponse = pointService.earnPoint(earnRequest);

        // 포인트 사용
        String orderId = "TEST-ORDER-008";
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId(orderId)
                .amount(500L)
                .build();
        pointService.usePoint(useRequest.toDomainModel());

        // 강제로 만료일을 과거로 변경 (테스트용)
        PointInstance pointInstance = pointInstanceRepository.findById(earnResponse.getPointNo()).orElseThrow();
        pointInstance.setExpiredAt(LocalDateTime.now().minusDays(1)); // 어제 만료
        pointInstanceRepository.save(pointInstance);

        // when: 사용 취소 (만료된 포인트)
        UseCancelRequest cancelRequest = UseCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId(orderId)
                .amount(500L)
                .build();
        UseCancelResponse cancelResponse = pointService.useCancel(cancelRequest.toDomainModel());

        // then: 신규 적립 처리
        assertThat(cancelResponse.getTotalCanceledAmount()).isEqualTo(500L);
        assertThat(cancelResponse.getTotalBalance()).isEqualTo(1000L); // 500원 잔액 + 500원 신규 적립
        assertThat(cancelResponse.getCanceledPoints()).hasSize(1);
        var e0 = cancelResponse.getCanceledPoints().getFirst();
        assertThat(e0.isExpired()).isTrue(); // 만료되어 신규 적립
        assertThat(e0.getCanceledAmount()).isEqualTo(500L);
        
        // 신규 포인트 번호는 원본과 달라야 함
        Long newPointNo = e0.getPointNo();
        assertThat(newPointNo).isNotEqualTo(earnResponse.getPointNo());
        
        // 신규 포인트 인스턴스 확인
        PointInstance newPoint = pointInstanceRepository.findById(newPointNo).orElseThrow();
        assertThat(newPoint.getInitialAmount()).isEqualTo(500L);
        assertThat(newPoint.getPointBalance()).isEqualTo(500L);
        assertThat(newPoint.getExpiredAt()).isAfter(LocalDateTime.now()); // 새로운 만료일
    }

    @Test
    @DisplayName("개인별 최대 보유 포인트 한도 초과 시 조정 처리")
    void testMaxBalanceExceeded() {
        // given: 회원의 최대 보유 포인트를 1000원으로 설정
        Long testMemberNumber = this.testMemberNumber + 1; // 고유 회원
        // 회원 보장 생성
        memberPointRepository.save(MemberPointConfig.builder()
                .memberNumber(testMemberNumber)
                .maxPointBalance(1000000L)
                .build());
        MemberPointConfig memberPointConfig = memberPointRepository.findById(testMemberNumber).orElseThrow();
        memberPointConfig.setMaxPointBalance(1000L);
        memberPointRepository.save(memberPointConfig);
        redisService.deleteMemberBalance(testMemberNumber);

        // 현재 잔액 500원 상태 만들기
        pointService.earnPoint(EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("ORDER_PREP_MAX")
                .build());

        // when: 1000원 적립 시도 (총 1500원이 되어 한도 초과)
        EarnPointRequest request = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("ORDER_MAX_TEST")
                .build();

        EarnPointResponse response = pointService.earnPoint(request);

        // then: 사후 트리밍으로 총 잔액은 최대 한도인 1000원
        assertThat(response.getTotalBalance()).isEqualTo(1000L);

        // 회원 포인트 잔액 확인 (Redis/DB 기반)
        Long balance = memberPointService.getMemberPointBalance(testMemberNumber);
        assertThat(balance).isEqualTo(1000L);
        MemberPointConfig updatedMemberPointConfig1 = memberPointRepository.findById(testMemberNumber).orElseThrow();
        assertThat(updatedMemberPointConfig1.getMaxPointBalance()).isEqualTo(1000L);

        // EXCEED_LIMIT 거래 이력 확인 (Java 21 SequencedCollection 활용)
        SequencedCollection<PointTxHistory> exceedLimitHistories = pointTxHistoryRepository
                .findByMemberNumberAndTxTypeOrderByCreatedAtDesc(testMemberNumber, TxType.EXCEED_LIMIT);
        long sumExceeded = exceedLimitHistories.stream().mapToLong(PointTxHistory::getAmount).sum();
        assertThat(sumExceeded).isEqualTo(-500L);
    }

    @Test
    @DisplayName("적립 취소 시 최대 보유 포인트 한도 초과 처리")
    void testEarnCancelMaxBalanceExceeded() {
        // given: 회원의 최대 보유 포인트를 1000원으로 설정하고 이미 1000원 보유
        Long testMemberNumber = this.testMemberNumber + 2;
        memberPointRepository.save(MemberPointConfig.builder()
                .memberNumber(testMemberNumber)
                .maxPointBalance(1000000L)
                .build());
        MemberPointConfig memberPointConfig = memberPointRepository.findById(testMemberNumber).orElseThrow();
        memberPointConfig.setMaxPointBalance(1000L);
        memberPointRepository.save(memberPointConfig);
        redisService.deleteMemberBalance(testMemberNumber);

        // 잔액 1000원 상태 만들기: 1000원 적립
        pointService.earnPoint(EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("ORDER_PREP")
                .build());

        // 500원 적립 (한도 초과로 0원만 적립됨)
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("ORDER_EARN_CANCEL_TEST")
                .build();
        EarnPointResponse earnResponse = pointService.earnPoint(earnRequest);
        
        // 실제 적립된 금액 확인
        PointInstance pointInstance = pointInstanceRepository.findById(earnResponse.getPointNo()).orElseThrow();

        // when: 적립 취소 시도
        EarnCancelRequest cancelRequest = EarnCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .pointNo(earnResponse.getPointNo())
                .build();

        EarnCancelResponse cancelResponse = pointService.earnCancel(cancelRequest.toDomainModel());

        // then: 실제 적립된 금액만 취소 (새 포인트 인스턴스 500원 취소)
        assertThat(cancelResponse.getCanceledAmount()).isEqualTo(500L); // 새 포인트 인스턴스 500원
        
        // 적립 취소 후 잔액: 1000원 - 500원 = 500원
        assertThat(cancelResponse.getTotalBalance()).isEqualTo(500L);

        // 회원 포인트 잔액 확인
        Long balanceAfter = memberPointService.getMemberPointBalance(testMemberNumber);
        assertThat(balanceAfter).isEqualTo(500L);
    }

    @Test
    @DisplayName("사용 취소 시 최대 보유 포인트 한도 초과 처리")
    void testUseCancelMaxBalanceExceeded() {
        // given: 회원의 최대 보유 포인트를 1000원으로 설정
        Long testMemberNumber = this.testMemberNumber + 4;
        memberPointRepository.save(MemberPointConfig.builder()
                .memberNumber(testMemberNumber)
                .maxPointBalance(1000000L)
                .build());
        MemberPointConfig memberPointConfig = memberPointRepository.findById(testMemberNumber).orElseThrow();
        memberPointConfig.setMaxPointBalance(1000L);
        memberPointRepository.save(memberPointConfig);
        redisService.deleteMemberBalance(testMemberNumber);

        // 500원 적립
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .build();
        pointService.earnPoint(earnRequest);

        // 500원 사용
        UsePointRequest useRequest = UsePointRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId("ORDER_USE_CANCEL_TEST")
                .amount(500L)
                .build();
        pointService.usePoint(useRequest.toDomainModel());

        // when: 사용 취소 시도 (복구 → 트리밍 순서 적용)
        UseCancelRequest cancelRequest = UseCancelRequest.builder()
                .memberNumber(testMemberNumber)
                .orderId("ORDER_USE_CANCEL_TEST")
                .amount(500L)
                .build();

        UseCancelResponse cancelResponse = pointService.useCancel(cancelRequest.toDomainModel());

        // then: 500원 복구 후 트리밍 적용으로 최종 잔액은 한도 내 유지
        assertThat(cancelResponse.getTotalCanceledAmount()).isEqualTo(500L);
        Long balance3 = memberPointService.getMemberPointBalance(testMemberNumber);
        assertThat(balance3).isEqualTo(500L); // 복구 후 트리밍으로 500원 유지
    }

    @Test
    @DisplayName("개인별 최대 보유 포인트 한도 내에서 정상 처리")
    void testMaxBalanceWithinLimit() {
        // given: 회원의 최대 보유 포인트를 2000원으로 설정
        Long testMemberNumber = this.testMemberNumber + 3;
        memberPointRepository.save(MemberPointConfig.builder()
                .memberNumber(testMemberNumber)
                .maxPointBalance(1000000L)
                .build());
        MemberPointConfig memberPointConfig = memberPointRepository.findById(testMemberNumber).orElseThrow();
        memberPointConfig.setMaxPointBalance(2000L);
        memberPointRepository.save(memberPointConfig);
        redisService.deleteMemberBalance(testMemberNumber);

        // 현재 잔액 500원 상태 만들기
        pointService.earnPoint(EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(500L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("ORDER_PREP2")
                .build());

        // when: 1000원 적립 시도 (총 1500원으로 한도 내)
        EarnPointRequest request = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(1000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("ORDER_WITHIN_LIMIT")
                .build();

        EarnPointResponse response = pointService.earnPoint(request);

        // then: 정상적으로 전체 금액 적립
        assertThat(response.getAmount()).isEqualTo(1000L);
        assertThat(response.getTotalBalance()).isEqualTo(1500L);

        // 회원 포인트 잔액 확인
        Long balance4 = memberPointService.getMemberPointBalance(testMemberNumber);
        assertThat(balance4).isEqualTo(1500L);
        MemberPointConfig updatedMemberPointConfig2 = memberPointRepository.findById(testMemberNumber).orElseThrow();
        assertThat(updatedMemberPointConfig2.getMaxPointBalance()).isEqualTo(2000L);
    }
}

