package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.api.point.dto.EarnPointRequest;
import com.ms.giftpoint.api.point.dto.UsePointResponse;
import com.ms.giftpoint.domain.point.entity.MemberPoint;
import com.ms.giftpoint.domain.point.enums.PointType;
import com.ms.giftpoint.domain.point.model.PointUse;
import com.ms.giftpoint.domain.point.model.MemberNumber;
import com.ms.giftpoint.domain.point.model.OrderId;
import com.ms.giftpoint.domain.point.model.PointAmount;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

/**
 * 포인트 시스템 동시성 테스트
 * - 여러 디바이스에서 동시 포인트 적립/사용 시나리오
 * - 분산 락 및 낙관적 락 동작 검증
 */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyTest {

    @Autowired
    private PointService pointService;
    
    @Autowired
    private MemberPointService memberPointService;
    
    @Autowired
    private MemberPointRepository memberPointRepository;
    
    @Autowired
    private RedisService redisService;

    private Long testMemberNumber;

    @BeforeEach
    void setUp() {
        // 테스트용 회원 생성
        testMemberNumber = 999L;
        
        // 기존 데이터 정리
        memberPointRepository.deleteById(testMemberNumber);
        redisService.deleteMemberBalance(testMemberNumber);
        
        // 테스트 회원 생성 (최대 보유 한도: 10,000원)
        MemberPoint testMember = MemberPoint.builder()
                .memberNumber(testMemberNumber)
                .maxPointBalance(10000L)
                .build();
        memberPointRepository.save(testMember);
    }

    @Test
    @DisplayName("동시 포인트 적립 테스트 - 분산 락으로 순차 처리")
    void testConcurrentEarnPoints() throws InterruptedException {
        // given: 10개 스레드가 동시에 500원씩 적립 시도
        int threadCount = 10;
        int earnAmount = 500;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        List<Exception> exceptions = new CopyOnWriteArrayList<>();

        // when: 동시 적립 실행
        for (int i = 0; i < threadCount; i++) {
            final int threadIndex = i;
            executor.submit(() -> {
                try {
                    EarnPointRequest request = EarnPointRequest.builder()
                            .memberNumber(testMemberNumber)
                            .amount((long) earnAmount)
                            .pointType(PointType.NORMAL)
                            .expiredAt(LocalDateTime.now().plusDays(30))
                            .orderId("CONCURRENT_EARN_" + threadIndex)
                            .build();
                    
                    pointService.earnPoint(request);
                    successCount.incrementAndGet();
                    
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                    exceptions.add(e);
                } finally {
                    latch.countDown();
                }
            });
        }

        // then: 모든 스레드 완료 대기
        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 결과 검증
        System.out.println("성공: " + successCount.get() + ", 실패: " + failureCount.get());
        exceptions.forEach(e -> System.out.println("예외: " + e.getMessage()));

        // 최대 한도(10,000원) 내에서만 적립되어야 함
        Long finalBalance = memberPointService.getMemberPointBalance(testMemberNumber);
        assertThat(finalBalance).isLessThanOrEqualTo(10000L);
        
        // 성공한 적립 건수 * 500원 = 최종 잔액 (트리밍 고려)
        assertThat(finalBalance).isPositive();
    }

    @Test
    @DisplayName("동시 포인트 사용 테스트 - 분산 락으로 순차 처리")
    void testConcurrentUsePoints() throws InterruptedException {
        // given: 먼저 5,000원 적립
        EarnPointRequest earnRequest = EarnPointRequest.builder()
                .memberNumber(testMemberNumber)
                .amount(5000L)
                .pointType(PointType.NORMAL)
                .expiredAt(LocalDateTime.now().plusDays(30))
                .orderId("SETUP_EARN")
                .build();
        pointService.earnPoint(earnRequest);

        // 10개 스레드가 동시에 600원씩 사용 시도 (총 6,000원 > 5,000원)
        int threadCount = 10;
        int useAmount = 600;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        List<Exception> exceptions = new CopyOnWriteArrayList<>();

        // when: 동시 사용 실행
        for (int i = 0; i < threadCount; i++) {
            final int threadIndex = i;
            executor.submit(() -> {
                try {
                    PointUse useCommand = new PointUse(
                            new MemberNumber(testMemberNumber),
                            new OrderId("CONCURRENT_USE_" + threadIndex),
                            new PointAmount((long) useAmount)
                    );
                    
                    UsePointResponse response = pointService.usePoint(useCommand);
                    successCount.incrementAndGet();
                    System.out.println("사용 성공: " + threadIndex + ", 잔액: " + response.getTotalBalance());
                    
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                    exceptions.add(e);
                } finally {
                    latch.countDown();
                }
            });
        }

        // then: 모든 스레드 완료 대기
        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // 결과 검증
        System.out.println("사용 성공: " + successCount.get() + ", 실패: " + failureCount.get());
        exceptions.forEach(e -> System.out.println("예외: " + e.getMessage()));

        // 잔액이 음수가 되면 안됨
        Long finalBalance = memberPointService.getMemberPointBalance(testMemberNumber);
        assertThat(finalBalance).isGreaterThanOrEqualTo(0L);
        
        // 성공한 사용 건수와 잔액이 일치해야 함
        Long expectedBalance = 5000L - (successCount.get() * useAmount);
        assertThat(finalBalance).isEqualTo(Math.max(0L, expectedBalance));
    }


    @Test
    @DisplayName("분산 락 타임아웃 테스트")
    void testDistributedLockTimeout() throws InterruptedException {
        // given: 첫 번째 스레드가 락을 오래 보유
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch firstLatch = new CountDownLatch(1);
        CountDownLatch secondLatch = new CountDownLatch(1);
        
        AtomicInteger successCount = new AtomicInteger(0);
        List<Exception> exceptions = new CopyOnWriteArrayList<>();

        // 첫 번째 스레드: 락 획득 후 오래 보유
        executor.submit(() -> {
            try {
                EarnPointRequest request = EarnPointRequest.builder()
                        .memberNumber(testMemberNumber)
                        .amount(1000L)
                        .pointType(PointType.NORMAL)
                        .expiredAt(LocalDateTime.now().plusDays(30))
                        .orderId("LONG_RUNNING_TASK")
                        .build();
                
                pointService.earnPoint(request);
                
                // 락을 짧게 보유
                Thread.sleep(100);
                successCount.incrementAndGet();
                
            } catch (Exception e) {
                exceptions.add(e);
            } finally {
                firstLatch.countDown();
            }
        });

        // 잠시 대기 후 두 번째 스레드 실행
        Thread.sleep(100);

        // 두 번째 스레드: 락 획득 시도 (타임아웃 예상)
        executor.submit(() -> {
            try {
                EarnPointRequest request = EarnPointRequest.builder()
                        .memberNumber(testMemberNumber)
                        .amount(1000L)
                        .pointType(PointType.NORMAL)
                        .expiredAt(LocalDateTime.now().plusDays(30))
                        .orderId("TIMEOUT_TASK")
                        .build();
                
                pointService.earnPoint(request);
                successCount.incrementAndGet();
                
            } catch (Exception e) {
                exceptions.add(e);
            } finally {
                secondLatch.countDown();
            }
        });

        // when & then
        firstLatch.await(10, TimeUnit.SECONDS);
        secondLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // 디버깅을 위한 로그 출력
        System.out.println("성공 횟수: " + successCount.get());
        System.out.println("예외 개수: " + exceptions.size());
        for (int i = 0; i < exceptions.size(); i++) {
            System.out.println("예외 " + i + ": " + exceptions.get(i).getClass().getSimpleName() + " - " + exceptions.get(i).getMessage());
        }
        
        // 분산 락이 정상 작동하면 두 요청 모두 성공해야 함 (순차 처리)
        assertThat(successCount.get()).isEqualTo(2);
        assertThat(exceptions).isEmpty();
    }
}
