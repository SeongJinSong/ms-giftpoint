package com.ms.giftpoint.domain.point.repository;

import com.ms.giftpoint.domain.point.entity.PointInstance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PointInstanceRepository extends JpaRepository<PointInstance, Long> {
    List<PointInstance> findByMemberNumberOrderByPointTypeDescExpiredAtAscPointNoAsc(Long memberNumber);
    List<PointInstance> findByMemberNumberAndExpiredAtAfterOrderByPointTypeDescExpiredAtAscPointNoAsc(Long memberNumber, LocalDateTime now);
    
    /**
     * 포인트 사용 시 우선순위에 따라 사용 가능한 포인트 조회
     * - MANUAL > NORMAL (enum 순서대로 ASC)
     * - 만료일이 짧은 순서 (expiredAt ASC)
     * - 잔액이 있는 포인트만 (pointBalance > 0)
     * 
     * 인덱스 활용: idx_point_instance_use (mem_no, point_type ASC, expired_at ASC, point_balance)
     */
    @Query("SELECT p FROM PointInstance p " +
           "WHERE p.memberNumber = :memberNumber " +
           "AND p.pointBalance > 0 " +
           "AND p.expiredAt > :now " +
           "ORDER BY p.pointType ASC, p.expiredAt ASC, p.pointNo ASC")
    List<PointInstance> findAvailablePointsForUse(@Param("memberNumber") Long memberNumber, 
                                                   @Param("now") LocalDateTime now);
    
    /**
     * 만료된 포인트 조회 (Java 21 Structured Concurrency용)
     */
    List<PointInstance> findByExpiredAtBeforeAndPointBalanceGreaterThan(LocalDateTime expiredAt, Long minBalance);
    
    /**
     * 만료된 포인트 건수 조회
     */
    Long countByExpiredAtBeforeAndPointBalanceGreaterThan(LocalDateTime expiredAt, Long minBalance);
    
    /**
     * 만료된 포인트 총 금액 조회
     */
    @Query("SELECT COALESCE(SUM(p.pointBalance), 0) FROM PointInstance p WHERE p.expiredAt < :expiredAt AND p.pointBalance > :minBalance")
    Long sumPointBalanceByExpiredAtBeforeAndPointBalanceGreaterThan(@Param("expiredAt") LocalDateTime expiredAt, 
                                                                   @Param("minBalance") Long minBalance);
    
    /**
     * 특정 회원의 포인트 인스턴스 잔액 합계 (데이터 정합성 체크용)
     */
    @Query("SELECT COALESCE(SUM(p.pointBalance), 0) FROM PointInstance p WHERE p.memberNumber = :memberNumber")
    Long sumPointBalanceByMemberNumber(@Param("memberNumber") Long memberNumber);
    
    /**
     * 특정 회원의 사용 가능한 포인트 잔액 합계 (만료되지 않은 것만)
     * - Redis 캐시 미스 시 실시간 계산용
     */
    @Query("SELECT COALESCE(SUM(p.pointBalance), 0) FROM PointInstance p " +
           "WHERE p.memberNumber = :memberNumber " +
           "AND p.pointBalance > 0 " +
           "AND p.expiredAt > :now")
    Long sumAvailablePointBalanceByMemberNumber(@Param("memberNumber") Long memberNumber, 
                                                 @Param("now") LocalDateTime now);
    
    /**
     * point_balance > point_init_balance인 건수 (정합성 체크용)
     */
    @Query("SELECT COUNT(p) FROM PointInstance p WHERE p.pointBalance > p.initialAmount")
    Long countInvalidBalance();
    
    /**
     * 만료되었으나 잔액이 있는 건수 (정합성 체크용)
     */
    @Query("SELECT COUNT(p) FROM PointInstance p WHERE p.expiredAt < :now AND p.pointBalance > 0")
    Long countExpiredWithBalance(@Param("now") LocalDateTime now);
}
