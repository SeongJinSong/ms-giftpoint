package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.MemberPoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MemberPointRepository extends JpaRepository<MemberPoint, Long> {
    Optional<MemberPoint> findByMemberNumber(Long memberNumber);
}
