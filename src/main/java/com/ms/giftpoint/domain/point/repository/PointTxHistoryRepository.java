package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PointTxHistoryRepository extends JpaRepository<PointTxHistory, Long> {
    List<PointTxHistory> findByMemberNumberOrderByCreatedAtDesc(Long memberNumber);
}
