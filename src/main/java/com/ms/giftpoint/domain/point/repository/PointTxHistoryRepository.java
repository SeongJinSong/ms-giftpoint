package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.TxType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PointTxHistoryRepository extends JpaRepository<PointTxHistory, Long> {
    List<PointTxHistory> findByMemberNumberOrderByCreatedAtDesc(Long memberNumber);
    
    /**
     * 특정 주문의 사용 이력 조회 (사용 순서 역순)
     */
    List<PointTxHistory> findByOrderIdAndTxTypeOrderByTxOrderDesc(String orderId, TxType txType);
    
    /**
     * 특정 회원의 EXCEED_LIMIT 거래 이력 조회
     */
    List<PointTxHistory> findByMemberNumberAndTxTypeOrderByCreatedAtDesc(Long memberNumber, TxType txType);
}
