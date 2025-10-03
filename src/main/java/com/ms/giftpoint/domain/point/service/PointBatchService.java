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
        
        // 모든 회원의 포인트 잔액 체크
        List<MemberPoint> allMembers = memberPointRepository.findAll();
        
        for (MemberPoint member : allMembers) {
            Long memberNumber = member.getMemberNumber();
            Long memberPointBalance = member.getPointBalance();
            
            // 1. point_instance 합계와 비교
            Long instanceSum = pointInstanceRepository.findAll().stream()
                    .filter(pi -> pi.getMemberNumber().equals(memberNumber))
                    .mapToLong(PointInstance::getPointBalance)
                    .sum();
            
            if (!memberPointBalance.equals(instanceSum)) {
                String errorMsg = String.format(
                    "[정합성 오류] 회원번호=%d, member_point.balance=%d, SUM(point_instance.balance)=%d",
                    memberNumber, memberPointBalance, instanceSum
                );
                log.error(errorMsg);
                errors.add(errorMsg);
            }
            
            // 2. point_tx_history 합계와 비교
            Long txHistorySum = pointTxHistoryRepository.findAll().stream()
                    .filter(tx -> tx.getMemberNumber().equals(memberNumber))
                    .filter(tx -> tx.getTxType() == TxType.EARN || 
                                  tx.getTxType() == TxType.EARN_CANCEL || 
                                  tx.getTxType() == TxType.USE || 
                                  tx.getTxType() == TxType.USE_CANCEL ||
                                  tx.getTxType() == TxType.EXCEED_LIMIT)
                    .mapToLong(PointTxHistory::getAmount)
                    .sum();
            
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
     */
    @Scheduled(cron = "0 30 * * * *") // 매 시 30분 실행
    @Transactional(readOnly = true)
    public void checkPointInstanceIntegrity() {
        log.info("=== PointInstance 정합성 체크 배치 시작 ===");
        
        List<String> errors = new ArrayList<>();
        List<PointInstance> allInstances = pointInstanceRepository.findAll();
        
        for (PointInstance instance : allInstances) {
            // point_balance가 point_init_balance를 초과하는지 체크
            if (instance.getPointBalance() > instance.getInitialAmount()) {
                String errorMsg = String.format(
                    "[PointInstance 규칙 위반] point_no=%d, point_balance=%d > point_init_balance=%d",
                    instance.getPointNo(), instance.getPointBalance(), instance.getInitialAmount()
                );
                log.error(errorMsg);
                errors.add(errorMsg);
            }
            
            // 만료된 포인트의 잔액이 0이 아닌지 체크
            if (instance.getExpiredAt().isBefore(LocalDateTime.now()) && instance.getPointBalance() > 0) {
                String errorMsg = String.format(
                    "[PointInstance 규칙 위반] point_no=%d, 만료되었으나 잔액 존재: balance=%d, expired_at=%s",
                    instance.getPointNo(), instance.getPointBalance(), instance.getExpiredAt()
                );
                log.error(errorMsg);
                errors.add(errorMsg);
            }
        }
        
        if (errors.isEmpty()) {
            log.info("=== PointInstance 정합성 체크 완료: 정상 (인스턴스 수: {}) ===", allInstances.size());
        } else {
            log.error("=== PointInstance 정합성 체크 완료: 오류 발견 {} 건 ===", errors.size());
        }
    }
}
