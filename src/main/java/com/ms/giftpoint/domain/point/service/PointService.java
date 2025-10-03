package com.ms.giftpoint.domain.point.service;

import com.ms.giftpoint.api.point.dto.EarnCancelResponse;
import com.ms.giftpoint.api.point.dto.EarnPointRequest;
import com.ms.giftpoint.api.point.dto.EarnPointResponse;
import com.ms.giftpoint.api.point.dto.UseCancelResponse;
import com.ms.giftpoint.api.point.dto.UsePointResponse;
import com.ms.giftpoint.global.exception.PointException;
import com.ms.giftpoint.domain.point.model.PointEarnCancel;
import com.ms.giftpoint.domain.point.model.PointUse;
import com.ms.giftpoint.domain.point.model.PointUseCancel;
import com.ms.giftpoint.domain.point.entity.MemberPoint;
import com.ms.giftpoint.domain.point.entity.PointInstance;
import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.enums.TxType;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import com.ms.giftpoint.domain.point.repository.PointInstanceRepository;
import com.ms.giftpoint.domain.point.repository.PointTxHistoryRepository;
import com.ms.giftpoint.domain.point.annotation.PointMetrics;
import com.ms.giftpoint.global.lock.DistributedLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 포인트 서비스
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PointService {

    private final ConfigService configService;
    private final MemberPointRepository memberPointRepository;
    private final PointInstanceRepository pointInstanceRepository;
    private final PointTxHistoryRepository pointTxHistoryRepository;
    private final RedisService redisService;
    private final MemberPointService memberPointService;

    /**
     * 포인트 적립 (AOP 분산 락 적용)
     */
    @DistributedLock(
        lockTimeoutSeconds = 10,
        waitTimeoutSeconds = 5,
        failureMessage = "포인트 적립 처리 중입니다. 잠시 후 다시 시도해주세요."
    )
    @PointMetrics(operation = "earn", description = "포인트 적립 작업")
    public EarnPointResponse earnPoint(@NonNull EarnPointRequest request) {
        log.info("포인트 적립 요청: 회원번호={}, 금액={}, 타입={}", 
                request.getMemberNumber(), request.getAmount(), request.getPointType());

        // 1. 설정값 조회 및 검증
        validateEarnRequest(request);

        // 2. 회원 포인트 잔액 조회 (회원이 존재하지 않으면 예외 발생)
        MemberPoint memberPoint = memberPointRepository.findById(request.getMemberNumber())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 회원입니다: " + request.getMemberNumber()));

        // 3. 현재 잔액 조회 (사후 트리밍 방식 적용 예정)
        Long currentBalance = memberPointService.getMemberPointBalance(request.getMemberNumber());
        Long adjustedAmount = request.getAmount();

        // 4. 포인트 인스턴스 생성 및 저장 (pointNo 생성을 위해 먼저 저장)
        PointInstance pointInstance = createPointInstance(request, adjustedAmount);
        pointInstanceRepository.save(pointInstance);

        // 5. 거래 이력 기록 (이제 pointNo가 생성됨)
        PointTxHistory txHistory = createTxHistory(request, pointInstance.getPointNo(), adjustedAmount);
        pointTxHistoryRepository.save(txHistory);

        // 6. 최대 보유 한도 초과 시 사후 트리밍 (사용 우선순위대로 차감)
        long tentativeBalance = currentBalance + adjustedAmount;
        long maxBalance = memberPoint.getMaxPointBalance();
        long trimmedAmount = 0L;
        if (tentativeBalance > maxBalance) {
            long exceedAmount = tentativeBalance - maxBalance;
            trimmedAmount = trimExceedAmount(memberPoint.getMemberNumber(), exceedAmount);
        }

        // 7. Redis Write-Through: 최종 잔액 반영 (캡 적용 후)
        Long newBalance = tentativeBalance - trimmedAmount;
        redisService.setMemberBalance(request.getMemberNumber(), newBalance);

        log.info("포인트 적립 완료: 포인트번호={}, 총잔액={}", 
                pointInstance.getPointNo(), newBalance);

        return EarnPointResponse.builder()
                .pointNo(pointInstance.getPointNo())
                .memberNumber(pointInstance.getMemberNumber())
                .amount(pointInstance.getInitialAmount())
                .pointType(pointInstance.getPointType())
                .expiredAt(pointInstance.getExpiredAt())
                .orderId(pointInstance.getOrderId())
                .totalBalance(newBalance)
                .createdAt(pointInstance.getCreatedAt())
                .build();
    }

    private void validateEarnRequest(@NonNull EarnPointRequest request) {
        // 1회 최소/최대 적립 금액 검증
        Long minEarnPerTx = Long.parseLong(configService.getConfigValue(ConfigKey.MIN_EARN_PER_TX));
        long maxEarnPerTx = Long.parseLong(configService.getConfigValue(ConfigKey.MAX_EARN_PER_TX));
        
        if (request.getAmount() < minEarnPerTx) {
            throw PointException.invalidAmount(request.getAmount());
        }
        if (request.getAmount() > maxEarnPerTx) {
            throw PointException.invalidAmount(request.getAmount());
        }

        // 만료일 검증
        int minExpireDays = Integer.parseInt(configService.getConfigValue(ConfigKey.MIN_EXPIRE_DAYS));
        int maxExpireDays = Integer.parseInt(configService.getConfigValue(ConfigKey.MAX_EXPIRE_DAYS));

        LocalDateTime minExpiredAt = LocalDateTime.now().plusDays(minExpireDays);
        LocalDateTime maxExpiredAt = LocalDateTime.now().plusDays(maxExpireDays);

        if (request.getExpiredAt().isBefore(minExpiredAt) || request.getExpiredAt().isAfter(maxExpiredAt)) {
            throw new IllegalArgumentException("만료일이 허용 범위를 벗어났습니다: " + minExpireDays + "일~" + maxExpireDays + "일");
        }
    }

    /**
     * 최대 보유 한도 초과분 사후 트리밍
     * - 사용 우선순위(MANUAL 우선, 만료 임박 순)대로 기존 인스턴스에서 차감
     * - 인스턴스별 EXCEED_LIMIT 거래 이력을 pointNo 포함하여 기록
     * - 반환값: 실제 차감된 금액
     */
    private long trimExceedAmount(@NonNull Long memberNumber, long exceedAmount) {
        if (exceedAmount <= 0) return 0L;

        long remaining = exceedAmount;
        List<PointInstance> points = pointInstanceRepository.findAvailablePointsForUse(memberNumber, LocalDateTime.now());
        int trimmedCount = 0;
        int order = 1; // 사용 순서와 동일 기준으로 트리밍 순서 부여

        for (PointInstance pi : points) {
            if (remaining <= 0) break;
            if (pi.getPointBalance() <= 0) continue;

            long deduct = Math.min(remaining, pi.getPointBalance());
            pi.setPointBalance(pi.getPointBalance() - deduct);
            pointInstanceRepository.save(pi);

            PointTxHistory h = PointTxHistory.builder()
                    .memberNumber(memberNumber)
                    .orderId(null)
                    .txType(TxType.EXCEED_LIMIT)
                    .txOrder(order++)
                    .pointNo(pi.getPointNo())
                    .amount(-deduct)
                    .build();
            pointTxHistoryRepository.save(h);

            remaining -= deduct;
            trimmedCount++;
        }

        long trimmed = exceedAmount - remaining;
        if (remaining > 0) {
            log.warn("사후 트리밍 미완료: 회원={}, 요청초과={}, 실제차감={}, 잔여초과={}", memberNumber, exceedAmount, trimmed, remaining);
        } else {
            log.info("사후 트리밍 완료: 회원={}, 총차감={}, 인스턴스수={}", memberNumber, trimmed, trimmedCount);
        }
        return trimmed;
    }

    private PointInstance createPointInstance(@NonNull EarnPointRequest request, Long adjustedAmount) {
        return PointInstance.builder()
                .memberNumber(request.getMemberNumber())
                .orderId(request.getOrderId())
                .pointType(request.getPointType())
                .initialAmount(adjustedAmount)
                .pointBalance(adjustedAmount)
                .expiredAt(request.getExpiredAt())
                .build();
    }

    private PointTxHistory createTxHistory(@NonNull EarnPointRequest request, Long pointNo, Long adjustedAmount) {
        return PointTxHistory.builder()
                .memberNumber(request.getMemberNumber())
                .orderId(request.getOrderId())
                .txType(TxType.EARN)
                .txOrder(null) // 적립은 순서 없음
                .pointNo(pointNo)
                .amount(adjustedAmount)
                .build();
    }

    /**
     * 포인트 적립 취소 (AOP 분산 락 적용)
     * - 사용된 금액이 있으면 취소 불가
     */
    @DistributedLock(
        lockTimeoutSeconds = 10,
        waitTimeoutSeconds = 5,
        failureMessage = "포인트 적립 취소 처리 중입니다. 잠시 후 다시 시도해주세요."
    )
    @PointMetrics(operation = "earn_cancel", description = "포인트 적립 취소 작업")
    public EarnCancelResponse earnCancel(@NonNull PointEarnCancel command) {
        log.info("포인트 적립 취소 요청: 회원번호={}, 포인트번호={}", 
                command.getMemberNumber(), command.getPointNumber());

        // 1. 포인트 인스턴스 조회
        PointInstance pointInstance = pointInstanceRepository.findById(command.getPointNumber().getValue())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 포인트입니다: " + command.getPointNumber()));

        // 2. 회원번호 검증
        if (!pointInstance.getMemberNumber().equals(command.getMemberNumber().getValue())) {
            throw new IllegalArgumentException("포인트 소유자가 아닙니다");
        }

        // 3. 사용 여부 확인 (USE 거래 이력 확인)
        // 트리밍(EXCEED_LIMIT)과 사용(USE)을 구분하여 검증
        List<PointTxHistory> useHistory = pointTxHistoryRepository
                .findByPointNoAndTxTypeOrderByCreatedAtDesc(pointInstance.getPointNo(), TxType.USE);
        
        if (!useHistory.isEmpty()) {
            throw new IllegalArgumentException(
                    "이미 사용된 포인트는 취소할 수 없습니다. 사용 이력: " + useHistory.size() + "건");
        }

        // 4. 회원 포인트 잔액 조회
        memberPointRepository.findById(command.getMemberNumber().getValue())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 회원입니다: " + command.getMemberNumber()));

        // 5. 포인트 인스턴스 잔액을 0으로 설정 (취소 처리)
        // 실제 적립된 금액만 취소 (EXCEED_LIMIT으로 트리밍된 경우 고려)
        Long actualEarnedAmount = pointInstance.getPointBalance(); // 트리밍 후 실제 남은 금액
        pointInstance.setPointBalance(0L);
        pointInstanceRepository.save(pointInstance);

        // 6. 취소 거래 이력 기록 (실제 적립된 금액만큼 음수로 기록)
        PointTxHistory cancelTxHistory = PointTxHistory.builder()
                .memberNumber(command.getMemberNumber().getValue())
                .orderId(pointInstance.getOrderId())
                .txType(TxType.EARN_CANCEL)
                .txOrder(null) // 적립 취소도 순서 없음
                .pointNo(command.getPointNumber().getValue())
                .amount(-actualEarnedAmount) // 실제 적립된 금액만큼 음수 기록
                .build();
        pointTxHistoryRepository.save(cancelTxHistory);

        // 7. Redis Write-Through: 실제 적립된 금액만 차감
        Long currentBalance = memberPointService.getMemberPointBalance(command.getMemberNumber().getValue());
        Long newBalance = currentBalance - actualEarnedAmount;
        redisService.setMemberBalance(command.getMemberNumber().getValue(), newBalance);

        log.info("포인트 적립 취소 완료: 포인트번호={}, 실제취소금액={}, 총잔액={}", 
                command.getPointNumber(), actualEarnedAmount, newBalance);

        return EarnCancelResponse.builder()
                .txNo(cancelTxHistory.getTxNo())
                .memberNumber(command.getMemberNumber().getValue())
                .pointNo(command.getPointNumber().getValue())
                .canceledAmount(actualEarnedAmount) // 실제 적립된 금액 반환
                .totalBalance(newBalance)
                .canceledAt(cancelTxHistory.getCreatedAt())
                .build();
    }

    /**
     * 포인트 사용 (AOP 분산 락 적용)
     * - 회원별 동시 사용 방지
     * - 낙관적 락으로 PointInstance 동시 수정 방지
     * - 우선순위: MANUAL > NORMAL, 만료일 짧은 순서
     */
    @DistributedLock(
        lockTimeoutSeconds = 15,
        waitTimeoutSeconds = 8,
        failureMessage = "포인트 사용 처리 중입니다. 잠시 후 다시 시도해주세요."
    )
    @PointMetrics(operation = "use", description = "포인트 사용 작업")
    public UsePointResponse usePoint(@NonNull PointUse command) {
        log.info("포인트 사용 요청: 회원번호={}, 주문번호={}, 금액={}",
                command.getMemberNumber(), command.getOrderId(), command.getAmount());

        // 1. 회원 존재 여부 확인
        memberPointRepository.findById(command.getMemberNumber().getValue())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 회원입니다: " + command.getMemberNumber()));

        // 2. 사용 가능한 잔액 확인 (Redis에서 조회)
        Long currentBalance = memberPointService.getMemberPointBalance(command.getMemberNumber().getValue());
        if (currentBalance < command.getAmount().getValue()) {
            throw new IllegalArgumentException(
                    "포인트 잔액이 부족합니다. 현재잔액=" + currentBalance
                            + ", 사용요청=" + command.getAmount());
        }

        // 3. 사용 가능한 포인트 조회 (우선순위 적용)
        List<PointInstance> availablePoints = pointInstanceRepository.findAvailablePointsForUse(
                command.getMemberNumber().getValue(), LocalDateTime.now());

        if (availablePoints.isEmpty()) {
            throw new IllegalArgumentException("사용 가능한 포인트가 없습니다");
        }

        // 4. 포인트 차감 및 거래 이력 기록
        Long remainingAmount = command.getAmount().getValue();
        List<UsePointResponse.UsedPointDetail> usedPointDetails = new ArrayList<>();
        int txOrder = 1; // 사용 순서

        for (PointInstance pointInstance : availablePoints) {
            if (remainingAmount <= 0) {
                break;
            }

            // 현재 포인트에서 차감할 금액 계산
            Long deductAmount = Math.min(remainingAmount, pointInstance.getPointBalance());

            // 포인트 잔액 차감 (분산 락으로 동시성 보장됨)
            pointInstance.setPointBalance(pointInstance.getPointBalance() - deductAmount);
            pointInstanceRepository.save(pointInstance);

            // 거래 이력 기록
            PointTxHistory txHistory = PointTxHistory.builder()
                    .memberNumber(command.getMemberNumber().getValue())
                    .orderId(command.getOrderId().getValue())
                    .txType(TxType.USE)
                    .txOrder(txOrder++)
                    .pointNo(pointInstance.getPointNo())
                    .amount(-deductAmount) // 사용은 음수로 기록
                    .build();
            pointTxHistoryRepository.save(txHistory);

            // 사용 상세 기록
            usedPointDetails.add(UsePointResponse.UsedPointDetail.builder()
                    .pointNo(pointInstance.getPointNo())
                    .usedAmount(deductAmount)
                    .build());

            remainingAmount -= deductAmount;

            log.debug("포인트 차감: 포인트번호={}, 차감금액={}, 남은잔액={}",
                    pointInstance.getPointNo(), deductAmount, pointInstance.getPointBalance());
        }

        // 5. Redis Write-Through: 잔액 차감
        Long newBalance = currentBalance - command.getAmount().getValue();
        redisService.setMemberBalance(command.getMemberNumber().getValue(), newBalance);

        log.info("포인트 사용 완료: 주문번호={}, 사용금액={}, 총잔액={}",
                command.getOrderId(), command.getAmount(), newBalance);

        return UsePointResponse.builder()
                .memberNumber(command.getMemberNumber().getValue())
                .orderId(command.getOrderId().getValue())
                .totalUsedAmount(command.getAmount().getValue())
                .totalBalance(newBalance)
                .usedPoints(usedPointDetails)
                .usedAt(LocalDateTime.now())
                .build();
    }

    /**
     * 포인트 사용 취소 (AOP 분산 락 적용)
     * - 전체 또는 일부 취소 가능
     * - 만료된 포인트는 신규 적립 처리
     */
    @DistributedLock(
        lockTimeoutSeconds = 15,
        waitTimeoutSeconds = 8,
        failureMessage = "포인트 사용 취소 처리 중입니다. 잠시 후 다시 시도해주세요."
    )
    @PointMetrics(operation = "use_cancel", description = "포인트 사용 취소 작업")
    public UseCancelResponse useCancel(@NonNull PointUseCancel command) {
        log.info("포인트 사용 취소 요청: 회원번호={}, 주문번호={}, 금액={}",
                command.getMemberNumber(), command.getOrderId(), command.getAmount());

        // 1. 회원 포인트 잔액 조회
        MemberPoint memberPoint = memberPointRepository.findById(command.getMemberNumber().getValue())
                .orElseThrow(() -> new IllegalArgumentException(
                        "존재하지 않는 회원입니다: " + command.getMemberNumber()));

        // 2. 해당 주문의 사용 이력 조회 (역순으로 - 최근 사용부터 취소)
        List<PointTxHistory> useHistories = pointTxHistoryRepository
                .findByOrderIdAndTxTypeOrderByTxOrderDesc(command.getOrderId().getValue(), TxType.USE);

        if (useHistories.isEmpty()) {
            throw new IllegalArgumentException("해당 주문의 사용 이력이 없습니다: " + command.getOrderId());
        }

        // 3. 취소 가능한 금액 확인
        Long totalUsedAmount = useHistories.stream()
                .mapToLong(h -> Math.abs(h.getAmount()))
                .sum();

        if (command.getAmount().getValue() > totalUsedAmount) {
            throw new IllegalArgumentException(
                    "취소 금액이 사용 금액을 초과합니다. 사용금액=" + totalUsedAmount
                            + ", 취소요청=" + command.getAmount());
        }

        // 4. 포인트 복구 및 거래 이력 기록 (역순으로 취소)
        long remainingCancelAmount = command.getAmount().getValue();
        List<UseCancelResponse.CanceledPointDetail> canceledPointDetails = new ArrayList<>();
        int txOrder = 1;
        LocalDateTime now = LocalDateTime.now();

        for (PointTxHistory useHistory : useHistories) {
            if (remainingCancelAmount <= 0) {
                break;
            }

            // 현재 이력에서 취소할 금액 계산
            long usedAmount = Math.abs(useHistory.getAmount());
            Long cancelAmount = Math.min(remainingCancelAmount, usedAmount);

            // 포인트 인스턴스 조회
            PointInstance pointInstance = pointInstanceRepository.findById(useHistory.getPointNo())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "포인트를 찾을 수 없습니다: " + useHistory.getPointNo()));

            boolean isExpired = pointInstance.getExpiredAt().isBefore(now);

            if (isExpired) {
                    // 만료된 포인트는 신규 적립
                    PointInstance newPoint = PointInstance.builder()
                            .memberNumber(command.getMemberNumber().getValue())
                            .orderId(command.getOrderId().getValue())
                            .pointType(pointInstance.getPointType()) // 원래 타입 유지
                            .initialAmount(cancelAmount)
                            .pointBalance(cancelAmount)
                            .expiredAt(LocalDateTime.now().plusDays(
                                    Integer.parseInt(configService.getConfigValue(ConfigKey.MAX_EXPIRE_DAYS)))) // 최대 만료일로 설정
                            .build();
                pointInstanceRepository.save(newPoint);

                log.info("만료된 포인트 신규 적립: 원본포인트번호={}, 신규포인트번호={}, 금액={}",
                        pointInstance.getPointNo(), newPoint.getPointNo(), cancelAmount);

                canceledPointDetails.add(UseCancelResponse.CanceledPointDetail.builder()
                        .pointNo(newPoint.getPointNo())
                        .canceledAmount(cancelAmount)
                        .isExpired(true)
                        .build());
            } else {
                // 만료되지 않은 포인트는 잔액 복구
                pointInstance.setPointBalance(pointInstance.getPointBalance() + cancelAmount);
                pointInstanceRepository.save(pointInstance);

                log.debug("포인트 잔액 복구: 포인트번호={}, 복구금액={}, 현재잔액={}",
                        pointInstance.getPointNo(), cancelAmount, pointInstance.getPointBalance());

                canceledPointDetails.add(UseCancelResponse.CanceledPointDetail.builder()
                        .pointNo(pointInstance.getPointNo())
                        .canceledAmount(cancelAmount)
                        .isExpired(false)
                        .build());
            }

            // 취소 거래 이력 기록 (양수로 기록)
            PointTxHistory cancelTxHistory = PointTxHistory.builder()
                    .memberNumber(command.getMemberNumber().getValue())
                    .orderId(command.getOrderId().getValue())
                    .txType(TxType.USE_CANCEL)
                    .txOrder(txOrder++)
                    .pointNo(useHistory.getPointNo())
                    .amount(cancelAmount) // 사용 취소는 양수로 기록
                    .build();
            pointTxHistoryRepository.save(cancelTxHistory);

            remainingCancelAmount -= cancelAmount;
        }

        // 5. Redis Write-Through: 잔액 증가 후 한도 초과 시 사후 트리밍
        long currentBalance = memberPointService.getMemberPointBalance(command.getMemberNumber().getValue());
        long tentativeBalance = currentBalance + command.getAmount().getValue();

        long trimmedAmount = 0L;
        if (tentativeBalance > memberPoint.getMaxPointBalance()) {
            long exceedAmount = tentativeBalance - memberPoint.getMaxPointBalance();
            trimmedAmount = trimExceedAmount(memberPoint.getMemberNumber(), exceedAmount);
        }

        Long newBalance = tentativeBalance - trimmedAmount;
        redisService.setMemberBalance(command.getMemberNumber().getValue(), newBalance);

        log.info("포인트 사용 취소 완료: 주문번호={}, 취소금액={}, 트리밍={}, 총잔액={}",
                command.getOrderId(), command.getAmount(), trimmedAmount, newBalance);

        return UseCancelResponse.builder()
                .memberNumber(command.getMemberNumber().getValue())
                .orderId(command.getOrderId().getValue())
                .totalCanceledAmount(command.getAmount().getValue())
                .totalBalance(newBalance)
                .canceledPoints(canceledPointDetails)
                .canceledAt(now)
                .build();
    }
}
