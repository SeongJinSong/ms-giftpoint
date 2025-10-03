package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.entity.MemberPoint;
import com.ms.giftpoint.domain.point.entity.PointInstance;
import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.TxType;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import com.ms.giftpoint.domain.point.repository.PointInstanceRepository;
import com.ms.giftpoint.domain.point.repository.PointTxHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    private final MemberPointRepository memberPointRepository;
    private final PointInstanceRepository pointInstanceRepository;
    private final PointTxHistoryRepository pointTxHistoryRepository;

    /**
     * 데이터 정합성 체크 배치 (1시간마다 실행)
     * - member_point.point_balance = SUM(point_instance.point_balance)
     * - member_point.point_balance = SUM(point_tx_history.amount WHERE tx_type IN ('EARN', 'EARN_CANCEL', 'USE', 'USE_CANCEL', 'EXCEED_LIMIT'))
     *
     * 실무에서는 이 배치가 여러 서버에서 중복 실행되지 않도록 분산 락(예: ShedLock)을 사용해야 함
     */
    @Scheduled(cron = "0 0 * * * *") // 매 시 정각 실행
    @Transactional(readOnly = true)
    public void checkDataIntegrity() {
        log.info("=== 데이터 정합성 체크 배치 시작 ===");
        
        List<String> errors = new ArrayList<>();
        
        // 모든 회원의 포인트 잔액 체크 (DB에서 직접 집계하여 성능 최적화)
        List<MemberPoint> allMembers = memberPointRepository.findAll();
        
        for (MemberPoint member : allMembers) {
            Long memberNumber = member.getMemberNumber();
            Long memberPointBalance = member.getPointBalance();
            
            // 1. point_instance 합계와 비교 (DB 단에서 집계)
            Long instanceSum = pointInstanceRepository.sumPointBalanceByMemberNumber(memberNumber);
            
            if (!memberPointBalance.equals(instanceSum)) {
                String errorMsg = String.format(
                    "[정합성 오류] 회원번호=%d, member_point.balance=%d, SUM(point_instance.balance)=%d",
                    memberNumber, memberPointBalance, instanceSum
                );
                log.error(errorMsg);
                errors.add(errorMsg);
            }
            
            // 2. point_tx_history 합계와 비교 (DB 단에서 집계)
            Long txHistorySum = pointTxHistoryRepository.sumAmountByMemberNumber(memberNumber);
            
            if (!memberPointBalance.equals(txHistorySum)) {
                String errorMsg = String.format(
                    "[정합성 오류] 회원번호=%d, member_point.balance=%d, SUM(point_tx_history.amount)=%d",
                    memberNumber, memberPointBalance, txHistorySum
                );
                log.error(errorMsg);
                errors.add(errorMsg);
            }
        }
        
        if (errors.isEmpty()) {
            log.info("=== 데이터 정합성 체크 완료: 정상 (회원 수: {}) ===", allMembers.size());
        } else {
            log.error("=== 데이터 정합성 체크 완료: 오류 발견 {} 건 ===", errors.size());
            // 실무에서는 여기서 Slack 알림 등을 보낼 수 있음
            // slackNotificationService.sendAlert("포인트 정합성 오류", String.join("\n", errors));
        }
    }
    
    /**
     * point_instance 비즈니스 규칙 체크 배치
     * - point_instance.point_balance <= point_instance.point_init_balance
     * 
     * 참고: 실무에서는 PointInstance가 많을 경우 페이징 처리하거나 
     * DB 단에서 직접 위반 건수를 체크하는 것이 더 효율적
     */
    @Scheduled(cron = "0 30 * * * *") // 매 시 30분 실행
    @Transactional(readOnly = true)
    public void checkPointInstanceIntegrity() {
        log.info("=== PointInstance 정합성 체크 배치 시작 ===");
        
        // 실무에서는 아래와 같이 DB에서 직접 COUNT 하는 것이 더 효율적:
        // @Query("SELECT COUNT(p) FROM PointInstance p WHERE p.pointBalance > p.initialAmount")
        // Long countInvalidBalance();
        // @Query("SELECT COUNT(p) FROM PointInstance p WHERE p.expiredAt < :now AND p.pointBalance > 0")
        // Long countExpiredWithBalance(@Param("now") LocalDateTime now);
        
        long totalCount = pointInstanceRepository.count();
        
        // 위반 건수만 빠르게 체크
        Long invalidBalanceCount = pointInstanceRepository.countInvalidBalance();
        Long expiredWithBalanceCount = pointInstanceRepository.countExpiredWithBalance(LocalDateTime.now());
        
        if (invalidBalanceCount > 0 || expiredWithBalanceCount > 0) {
            log.error("=== PointInstance 정합성 체크 완료: 오류 발견 ===");
            if (invalidBalanceCount > 0) {
                log.error("[PointInstance 규칙 위반] point_balance > point_init_balance 건수: {}", invalidBalanceCount);
            }
            if (expiredWithBalanceCount > 0) {
                log.error("[PointInstance 규칙 위반] 만료되었으나 잔액 존재 건수: {}", expiredWithBalanceCount);
            }
            // 실무에서는 여기서 Slack 알림
        } else {
            log.info("=== PointInstance 정합성 체크 완료: 정상 (인스턴스 수: {}) ===", totalCount);
        }
    }

    /**
     * 만료된 포인트 정리 배치 (매일 새벽 2시 실행)
     * - point_instance.point_balance를 0으로 업데이트 (디스크 공간 절약)
     * - point_tx_history에 EXPIRED 기록 (감사 로그)
     * - member_point.point_balance 차감
     * 
     * 참고: 실제 만료 처리는 조회/사용 시점에 실시간으로 처리됨 (expiredAt > now)
     *       이 배치는 단순히 이미 사용 불가능한 포인트를 정리하는 역할
     *       따라서 동시성 문제가 발생하지 않음 (조회 쿼리에서 이미 제외된 포인트만 처리)
     */
    @Scheduled(cron = "0 0 2 * * *") // 매일 새벽 2시 실행
    @Transactional
    public void cleanupExpiredPoints() {
        log.info("=== 만료된 포인트 정리 배치 시작 ===");
        
        LocalDateTime now = LocalDateTime.now();
        
        // 만료되었으나 아직 정리되지 않은 포인트 조회
        List<PointInstance> expiredPoints = pointInstanceRepository
            .findByExpiredAtBeforeAndPointBalanceGreaterThan(now, 0L);
        
        if (expiredPoints.isEmpty()) {
            log.info("정리할 만료 포인트 없음");
            return;
        }
        
        int cleanedCount = 0;
        long totalAmount = 0L;
        
        for (PointInstance instance : expiredPoints) {
            Long expiredAmount = instance.getPointBalance();
            
            // 1. point_instance 잔액을 0으로 (디스크 공간 절약)
            instance.setPointBalance(0L);
            pointInstanceRepository.save(instance);
            
            // 2. member_point 잔액 차감
            MemberPoint memberPoint = memberPointRepository.findById(instance.getMemberNumber())
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다: " + instance.getMemberNumber()));
            memberPoint.setPointBalance(memberPoint.getPointBalance() - expiredAmount);
            memberPointRepository.save(memberPoint);
            
            // 3. 거래 이력 기록 (감사 로그)
            PointTxHistory txHistory = PointTxHistory.builder()
                .memberNumber(instance.getMemberNumber())
                .orderId(instance.getOrderId())
                .txType(TxType.EXPIRED)
                .pointNo(instance.getPointNo())
                .amount(-expiredAmount) // 만료는 음수로 기록
                .build();
            pointTxHistoryRepository.save(txHistory);
            
            cleanedCount++;
            totalAmount += expiredAmount;
            
            log.debug("만료 포인트 정리: 포인트번호={}, 회원번호={}, 만료금액={}", 
                    instance.getPointNo(), instance.getMemberNumber(), expiredAmount);
        }
        
        log.info("=== 만료된 포인트 정리 완료: {} 건, 총 {} 원 ===", cleanedCount, totalAmount);
    }

    /**
     * 수동 데이터 정합성 체크 실행
     */
    public void runCheckDataIntegrityManually() {
        checkDataIntegrity();
    }

    /**
     * 수동 PointInstance 정합성 체크 실행
     */
    public void runCheckPointInstanceIntegrityManually() {
        checkPointInstanceIntegrity();
    }

    /**
     * 수동 만료 포인트 정리 실행
     */
    public void runCleanupExpiredPointsManually() {
        cleanupExpiredPoints();
    }
}
