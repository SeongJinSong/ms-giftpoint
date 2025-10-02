package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointBalance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PointBalanceRepository extends JpaRepository<PointBalance, Long> {
    Optional<PointBalance> findByMemberNumber(Long memberNumber);
}
