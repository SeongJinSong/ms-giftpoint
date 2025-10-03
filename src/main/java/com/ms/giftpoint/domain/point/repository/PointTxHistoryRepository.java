package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointTxHistory;
import com.ms.giftpoint.domain.point.enums.TxType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
    
    /**
     * 특정 포인트 인스턴스의 특정 거래 유형 이력 조회
     */
    List<PointTxHistory> findByPointNoAndTxTypeOrderByCreatedAtDesc(Long pointNo, TxType txType);
    
    /**
     * 특정 회원의 거래 금액 합계 (데이터 정합성 체크용)
     * EARN, EARN_CANCEL, USE, USE_CANCEL, EXCEED_LIMIT의 amount 합계
     */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM PointTxHistory t " +
           "WHERE t.memberNumber = :memberNumber " +
           "AND t.txType IN ('EARN', 'EARN_CANCEL', 'USE', 'USE_CANCEL', 'EXCEED_LIMIT')")
    Long sumAmountByMemberNumber(@Param("memberNumber") Long memberNumber);
}
