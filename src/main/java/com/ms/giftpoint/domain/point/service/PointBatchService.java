package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.entity.PointInstance;
import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.TxType;
import com.ms.giftpoint.domain.point.repository.PointInstanceRepository;
import com.ms.giftpoint.domain.point.repository.PointTxHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Java 21 Structured Concurrency를 활용한 포인트 배치 처리 서비스
 * - 여러 작업을 묶어서 실행/종료/예외 처리를 한 단위로 관리
 * - ExecutorService보다 직관적이고 에러 관리 용이
 * - Virtual Threads와 함께 사용하여 성능 최적화
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PointBatchService {

    private final PointInstanceRepository pointInstanceRepository;
    private final PointTxHistoryRepository pointTxHistoryRepository;

    /**
     * 만료된 포인트 정리 배치
     * CompletableFuture를 활용한 안전한 병렬 처리
     */
    public BatchResult cleanupExpiredPoints(@NonNull LocalDateTime currentTime) {
        log.info("만료된 포인트 정리 배치 시작: {}", currentTime);
        
        try {
            // 1. 만료된 포인트 조회 작업
            CompletableFuture<List<PointInstance>> expiredPointsTask = CompletableFuture.supplyAsync(() -> 
                pointInstanceRepository.findByExpiredAtBeforeAndPointBalanceGreaterThan(currentTime, 0L)
            );
            
            // 2. 만료된 포인트 통계 조회 작업
            CompletableFuture<Long> expiredCountTask = CompletableFuture.supplyAsync(() -> 
                pointInstanceRepository.countByExpiredAtBeforeAndPointBalanceGreaterThan(currentTime, 0L)
            );
            
            // 3. 만료된 포인트 총 금액 조회 작업
            CompletableFuture<Long> expiredAmountTask = CompletableFuture.supplyAsync(() -> 
                pointInstanceRepository.sumPointBalanceByExpiredAtBeforeAndPointBalanceGreaterThan(currentTime, 0L)
            );
            
            // 모든 작업 완료 대기
            CompletableFuture<Void> allTasks = CompletableFuture.allOf(expiredPointsTask, expiredCountTask, expiredAmountTask);
            allTasks.get(); // 모든 작업 완료까지 대기
            
            // 결과 수집
            List<PointInstance> expiredPoints = expiredPointsTask.get();
            Long expiredCount = expiredCountTask.get();
            Long expiredAmount = expiredAmountTask.get();
            
            // 만료된 포인트 처리
            int processedCount = processExpiredPoints(expiredPoints);
            
            log.info("만료된 포인트 정리 배치 완료: 처리건수={}, 만료건수={}, 만료금액={}", 
                    processedCount, expiredCount, expiredAmount);
            
            return new BatchResult("EXPIRED_POINTS_CLEANUP", processedCount, 
                    expiredCount.intValue(), 0, LocalDateTime.now());
            
        } catch (Exception e) {
            log.error("만료된 포인트 정리 배치 실패", e);
            return new BatchResult("EXPIRED_POINTS_CLEANUP", 0, 0, 1, LocalDateTime.now());
        }
    }

    /**
     * 포인트 잔액 정산 배치
     * CompletableFuture를 활용한 안전한 병렬 처리
     */
    public BatchResult reconcilePointBalances() {
        log.info("포인트 잔액 정산 배치 시작");
        
        try {
            // 1. 모든 포인트 인스턴스 조회 작업
            CompletableFuture<List<PointInstance>> allInstancesTask = CompletableFuture.supplyAsync(() -> 
                pointInstanceRepository.findAll()
            );
            
            // 2. 포인트 잔액 통계 조회 작업
            CompletableFuture<PointBalanceStats> balanceStatsTask = CompletableFuture.supplyAsync(() -> 
                calculatePointBalanceStats()
            );
            
            // 모든 작업 완료 대기
            CompletableFuture<Void> allTasks = CompletableFuture.allOf(allInstancesTask, balanceStatsTask);
            allTasks.get();
            
            // 결과 수집
            List<PointInstance> allInstances = allInstancesTask.get();
            PointBalanceStats balanceStats = balanceStatsTask.get();
            
            // 정산 처리
            int processedCount = reconcileBalances(allInstances, balanceStats);
            
            log.info("포인트 잔액 정산 배치 완료: 처리건수={}, 총잔액={}, 총인스턴스={}", 
                    processedCount, balanceStats.totalBalance(), balanceStats.instanceCount());
            
            return new BatchResult("POINT_BALANCE_RECONCILE", processedCount, 
                    balanceStats.instanceCount(), 0, LocalDateTime.now());
            
        } catch (Exception e) {
            log.error("포인트 잔액 정산 배치 실패", e);
            return new BatchResult("POINT_BALANCE_RECONCILE", 0, 0, 1, LocalDateTime.now());
        }
    }

    /**
     * 포인트 사용 통계 배치
     * CompletableFuture를 활용한 안전한 병렬 처리
     */
    public BatchResult generateUsageStatistics(@NonNull LocalDateTime startDate, @NonNull LocalDateTime endDate) {
        log.info("포인트 사용 통계 배치 시작: {} ~ {}", startDate, endDate);
        
        try {
            // 1. 기간별 포인트 사용 통계 조회
            CompletableFuture<UsageStats> usageStatsTask = CompletableFuture.supplyAsync(() -> 
                calculateUsageStats(startDate, endDate)
            );
            
            // 2. 기간별 포인트 적립 통계 조회
            CompletableFuture<EarnStats> earnStatsTask = CompletableFuture.supplyAsync(() -> 
                calculateEarnStats(startDate, endDate)
            );
            
            // 3. 기간별 포인트 취소 통계 조회
            CompletableFuture<CancelStats> cancelStatsTask = CompletableFuture.supplyAsync(() -> 
                calculateCancelStats(startDate, endDate)
            );
            
            // 모든 작업 완료 대기
            CompletableFuture<Void> allTasks = CompletableFuture.allOf(usageStatsTask, earnStatsTask, cancelStatsTask);
            allTasks.get();
            
            // 결과 수집
            UsageStats usageStats = usageStatsTask.get();
            EarnStats earnStats = earnStatsTask.get();
            CancelStats cancelStats = cancelStatsTask.get();
            
            // 통계 처리
            int processedCount = processStatistics(usageStats, earnStats, cancelStats);
            
            log.info("포인트 사용 통계 배치 완료: 처리건수={}, 사용금액={}, 적립금액={}, 취소금액={}", 
                    processedCount, usageStats.totalAmount(), earnStats.totalAmount(), cancelStats.totalAmount());
            
            return new BatchResult("USAGE_STATISTICS", processedCount, 
                    usageStats.transactionCount() + earnStats.transactionCount() + cancelStats.transactionCount(), 
                    0, LocalDateTime.now());
            
        } catch (Exception e) {
            log.error("포인트 사용 통계 배치 실패", e);
            return new BatchResult("USAGE_STATISTICS", 0, 0, 1, LocalDateTime.now());
        }
    }

    /**
     * 만료된 포인트 처리
     * 포인트 만료 시 거래 이력에 EXPIRED 타입으로 기록
     */
    private int processExpiredPoints(@NonNull List<PointInstance> expiredPoints) {
        int processedCount = 0;
        for (PointInstance point : expiredPoints) {
            try {
                // 만료된 포인트 처리 로직
                Long expiredAmount = point.getPointBalance();
                point.setPointBalance(0L);
                pointInstanceRepository.save(point);
                
                // 만료 거래 이력 기록
                PointTxHistory expiredTxHistory = PointTxHistory.builder()
                        .memberNumber(point.getMemberNumber())
                        .orderId(null) // 만료는 주문과 무관
                        .txType(TxType.EXPIRED)
                        .txOrder(null) // 만료는 순서 없음
                        .pointNo(point.getPointNo())
                        .amount(-expiredAmount) // 만료는 음수로 기록
                        .build();
                pointTxHistoryRepository.save(expiredTxHistory);
                
                processedCount++;
                
                // 로깅
                log.info("포인트 만료 처리: 회원번호={}, 만료금액={}, 만료시간={}", 
                        point.getMemberNumber(), expiredAmount, point.getExpiredAt());
            } catch (Exception e) {
                log.error("만료된 포인트 처리 실패: 포인트번호={}", point.getPointNo(), e);
            }
        }
        return processedCount;
    }

    /**
     * 포인트 잔액 정산
     */
    private int reconcileBalances(@NonNull List<PointInstance> allInstances, @NonNull PointBalanceStats balanceStats) {
        // 정산 로직 구현
        return allInstances.size();
    }

    /**
     * 통계 처리
     */
    private int processStatistics(@NonNull UsageStats usageStats, @NonNull EarnStats earnStats, @NonNull CancelStats cancelStats) {
        // 통계 처리 로직 구현
        return usageStats.transactionCount() + earnStats.transactionCount() + cancelStats.transactionCount();
    }

    /**
     * 포인트 잔액 통계 계산
     */
    private PointBalanceStats calculatePointBalanceStats() {
        // 통계 계산 로직 구현
        return new PointBalanceStats(0L, 0);
    }

    /**
     * 사용 통계 계산
     */
    private UsageStats calculateUsageStats(@NonNull LocalDateTime startDate, @NonNull LocalDateTime endDate) {
        // 사용 통계 계산 로직 구현
        return new UsageStats(0L, 0);
    }

    /**
     * 적립 통계 계산
     */
    private EarnStats calculateEarnStats(@NonNull LocalDateTime startDate, @NonNull LocalDateTime endDate) {
        // 적립 통계 계산 로직 구현
        return new EarnStats(0L, 0);
    }

    /**
     * 취소 통계 계산
     */
    private CancelStats calculateCancelStats(@NonNull LocalDateTime startDate, @NonNull LocalDateTime endDate) {
        // 취소 통계 계산 로직 구현
        return new CancelStats(0L, 0);
    }

    /**
     * 배치 결과를 나타내는 Record
     */
    public record BatchResult(
            String batchType,
            int processedCount,
            int successCount,
            int failureCount,
            LocalDateTime completedAt
    ) {}

    /**
     * 포인트 잔액 통계를 나타내는 Record
     */
    public record PointBalanceStats(
            Long totalBalance,
            int instanceCount
    ) {}

    /**
     * 사용 통계를 나타내는 Record
     */
    public record UsageStats(
            Long totalAmount,
            int transactionCount
    ) {}

    /**
     * 적립 통계를 나타내는 Record
     */
    public record EarnStats(
            Long totalAmount,
            int transactionCount
    ) {}

    /**
     * 취소 통계를 나타내는 Record
     */
    public record CancelStats(
            Long totalAmount,
            int transactionCount
    ) {}
}
