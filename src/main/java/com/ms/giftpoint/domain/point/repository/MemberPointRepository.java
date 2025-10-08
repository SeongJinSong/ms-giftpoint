package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.MemberPointConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MemberPointRepository extends JpaRepository<MemberPointConfig, Long> {
    Optional<MemberPointConfig> findByMemberNumber(Long memberNumber);
}
