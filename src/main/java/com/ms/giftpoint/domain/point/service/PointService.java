package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.domain.point.dto.EarnCancelRequest;
import com.ms.giftpoint.domain.point.dto.EarnCancelResponse;
import com.ms.giftpoint.domain.point.dto.EarnPointRequest;
import com.ms.giftpoint.domain.point.dto.EarnPointResponse;
import com.ms.giftpoint.domain.point.entity.PointBalance;
import com.ms.giftpoint.domain.point.entity.PointInstance;
import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.enums.TxType;
import com.ms.giftpoint.domain.point.repository.PointBalanceRepository;
import com.ms.giftpoint.domain.point.repository.PointInstanceRepository;
import com.ms.giftpoint.domain.point.repository.PointTxHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 포인트 서비스
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PointService {

    private final ConfigService configService;
    private final PointBalanceRepository pointBalanceRepository;
    private final PointInstanceRepository pointInstanceRepository;
    private final PointTxHistoryRepository pointTxHistoryRepository;

    /**
     * 포인트 적립
     */
    public EarnPointResponse earnPoint(EarnPointRequest request) {
        log.info("포인트 적립 요청: 회원번호={}, 금액={}, 타입={}", 
                request.getMemberNumber(), request.getAmount(), request.getPointType());

        // 1. 설정값 조회 및 검증
        validateEarnRequest(request);

        // 2. 회원 포인트 잔액 조회 (회원이 존재하지 않으면 예외 발생)
        PointBalance pointBalance = pointBalanceRepository.findById(request.getMemberNumber())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 회원입니다: " + request.getMemberNumber()));

        // 3. 최대 보유 금액 검증
        validateMaxBalance(pointBalance, request.getAmount());

        // 4. 포인트 인스턴스 생성 및 저장 (pointNo 생성을 위해 먼저 저장)
        PointInstance pointInstance = createPointInstance(request);
        pointInstanceRepository.save(pointInstance);

        // 5. 포인트 잔액 증가
        pointBalance.increaseBalance(request.getAmount());

        // 6. 거래 이력 기록 (이제 pointNo가 생성됨)
        PointTxHistory txHistory = createTxHistory(request, pointInstance.getPointNo());

        // 7. 저장
        pointBalanceRepository.save(pointBalance);
        pointTxHistoryRepository.save(txHistory);

        log.info("포인트 적립 완료: 포인트번호={}, 총잔액={}", 
                pointInstance.getPointNo(), pointBalance.getPointBalance());

        return EarnPointResponse.builder()
                .pointNo(pointInstance.getPointNo())
                .memberNumber(pointInstance.getMemberNumber())
                .amount(pointInstance.getInitialAmount())
                .pointType(pointInstance.getPointType())
                .expiredAt(pointInstance.getExpiredAt())
                .orderId(pointInstance.getOrderId())
                .totalBalance(pointBalance.getPointBalance())
                .createdAt(pointInstance.getCreatedAt())
                .build();
    }

    private void validateEarnRequest(EarnPointRequest request) {
        // 1회 최소/최대 적립 금액 검증
        Long minEarnPerTx = Long.parseLong(configService.getConfigValue(ConfigKey.MIN_EARN_PER_TX));
        Long maxEarnPerTx = Long.parseLong(configService.getConfigValue(ConfigKey.MAX_EARN_PER_TX));
        
        if (request.getAmount() < minEarnPerTx) {
            throw new IllegalArgumentException("1회 최소 적립 금액 미만입니다: " + minEarnPerTx);
        }
        if (request.getAmount() > maxEarnPerTx) {
            throw new IllegalArgumentException("1회 최대 적립 금액을 초과했습니다: " + maxEarnPerTx);
        }

        // 만료일 검증
        Integer minExpireDays = Integer.parseInt(configService.getConfigValue(ConfigKey.MIN_EXPIRE_DAYS));
        Integer maxExpireDays = Integer.parseInt(configService.getConfigValue(ConfigKey.MAX_EXPIRE_DAYS));

        LocalDateTime minExpiredAt = LocalDateTime.now().plusDays(minExpireDays);
        LocalDateTime maxExpiredAt = LocalDateTime.now().plusDays(maxExpireDays);

        if (request.getExpiredAt().isBefore(minExpiredAt) || request.getExpiredAt().isAfter(maxExpiredAt)) {
            throw new IllegalArgumentException("만료일이 허용 범위를 벗어났습니다: " + minExpireDays + "일~" + maxExpireDays + "일");
        }
    }

    private void validateMaxBalance(PointBalance pointBalance, Long amount) {
        if (pointBalance.getPointBalance() + amount > pointBalance.getMaxPointBalance()) {
            throw new IllegalArgumentException("최대 보유 금액을 초과합니다: " + pointBalance.getMaxPointBalance());
        }
    }

    private PointInstance createPointInstance(EarnPointRequest request) {
        return PointInstance.builder()
                .memberNumber(request.getMemberNumber())
                .orderId(request.getOrderId())
                .pointType(request.getPointType())
                .initialAmount(request.getAmount())
                .pointBalance(request.getAmount())
                .expiredAt(request.getExpiredAt())
                .build();
    }

    private PointTxHistory createTxHistory(EarnPointRequest request, Long pointNo) {
        return PointTxHistory.builder()
                .memberNumber(request.getMemberNumber())
                .orderId(request.getOrderId())
                .txType(TxType.EARN)
                .txOrder(null) // 적립은 순서 없음
                .pointNo(pointNo)
                .amount(request.getAmount())
                .build();
    }

    /**
     * 포인트 적립 취소
     * - 사용된 금액이 있으면 취소 불가
     */
    public EarnCancelResponse earnCancel(EarnCancelRequest request) {
        log.info("포인트 적립 취소 요청: 회원번호={}, 포인트번호={}", 
                request.getMemberNumber(), request.getPointNo());

        // 1. 포인트 인스턴스 조회
        PointInstance pointInstance = pointInstanceRepository.findById(request.getPointNo())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 포인트입니다: " + request.getPointNo()));

        // 2. 회원번호 검증
        if (!pointInstance.getMemberNumber().equals(request.getMemberNumber())) {
            throw new IllegalArgumentException("포인트 소유자가 아닙니다");
        }

        // 3. 사용 여부 확인 (초기 금액과 현재 잔액 비교)
        if (!pointInstance.getInitialAmount().equals(pointInstance.getPointBalance())) {
            throw new IllegalArgumentException(
                    "이미 사용된 포인트는 취소할 수 없습니다. 초기금액=" + pointInstance.getInitialAmount() 
                    + ", 현재잔액=" + pointInstance.getPointBalance());
        }

        // 4. 회원 포인트 잔액 조회
        PointBalance pointBalance = pointBalanceRepository.findById(request.getMemberNumber())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 회원입니다: " + request.getMemberNumber()));

        // 5. 포인트 인스턴스 잔액을 0으로 설정 (취소 처리)
        Long canceledAmount = pointInstance.getInitialAmount();
        pointInstance.setPointBalance(0L);

        // 6. 회원 포인트 잔액 감소
        pointBalance.decreaseBalance(canceledAmount);

        // 7. 취소 거래 이력 기록 (음수로 기록)
        PointTxHistory cancelTxHistory = PointTxHistory.builder()
                .memberNumber(request.getMemberNumber())
                .orderId(pointInstance.getOrderId())
                .txType(TxType.EARN_CANCEL)
                .txOrder(null) // 적립 취소도 순서 없음
                .pointNo(request.getPointNo())
                .amount(-canceledAmount) // 음수로 기록
                .build();

        // 8. 저장
        pointInstanceRepository.save(pointInstance);
        pointBalanceRepository.save(pointBalance);
        pointTxHistoryRepository.save(cancelTxHistory);

        log.info("포인트 적립 취소 완료: 포인트번호={}, 취소금액={}, 총잔액={}", 
                request.getPointNo(), canceledAmount, pointBalance.getPointBalance());

        return EarnCancelResponse.builder()
                .txNo(cancelTxHistory.getTxNo())
                .memberNumber(request.getMemberNumber())
                .pointNo(request.getPointNo())
                .canceledAmount(canceledAmount)
                .totalBalance(pointBalance.getPointBalance())
                .canceledAt(cancelTxHistory.getCreatedAt())
                .build();
    }
}
