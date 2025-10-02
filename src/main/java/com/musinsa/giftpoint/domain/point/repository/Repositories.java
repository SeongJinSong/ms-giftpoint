package com.musinsa.giftpoint.domain.point.repository;

import com.musinsa.giftpoint.domain.point.PointBalance;
import com.musinsa.giftpoint.domain.point.PointConfig;
import com.musinsa.giftpoint.domain.point.enums.ConfigKey;
import com.musinsa.giftpoint.domain.point.PointInstance;
import com.musinsa.giftpoint.domain.point.PointTxHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PointConfigRepository extends JpaRepository<PointConfig, ConfigKey> {
}

public interface PointBalanceRepository extends JpaRepository<PointBalance, Long> {
    Optional<PointBalance> findByMemberNumber(Long memberNumber);
}

public interface PointInstanceRepository extends JpaRepository<PointInstance, Long> {
    List<PointInstance> findByMemberNumberOrderByPointTypeDescExpiredAtAscPointNoAsc(Long memberNumber);
    List<PointInstance> findByMemberNumberAndExpiredAtAfterOrderByPointTypeDescExpiredAtAscPointNoAsc(Long memberNumber, LocalDate now);
}

public interface PointTxHistoryRepository extends JpaRepository<PointTxHistory, Long> {
    List<PointTxHistory> findByMemberNumberOrderByCreatedAtDesc(Long memberNumber);
}


