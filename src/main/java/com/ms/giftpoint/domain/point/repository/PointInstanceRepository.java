package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PointInstanceRepository extends JpaRepository<PointInstance, Long> {
    List<PointInstance> findByMemberNumberOrderByPointTypeDescExpiredAtAscPointNoAsc(Long memberNumber);
    List<PointInstance> findByMemberNumberAndExpiredAtAfterOrderByPointTypeDescExpiredAtAscPointNoAsc(Long memberNumber, LocalDateTime now);
}
