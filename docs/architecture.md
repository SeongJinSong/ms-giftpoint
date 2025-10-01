# 아키텍처 (AWS 기반, 핵심 요약)

## 목표
- 고성능/일관성 포인트 시스템
- Redis 선차감 + DB 진실원칙 + 만료/정합성 보정

## 구성 개요 (Prod 상정)
- 네트워크: VPC (공/사 서브넷), NAT Gateway
- Ingress: CloudFront → ALB
- Compute: ECS/EKS (API), Auto Scaling
- 데이터: RDS(MySQL, Multi-AZ), ElastiCache Redis(Cluster)
- 스트리밍: MSK(Kafka) ← 포인트 이벤트 발행(추후 정산/리포트/모니터링)
- 배치/스케줄: Spring Batch on ECS(EKS CronJob)
- 관측: CloudWatch/X-Ray/ALB Access Log, S3 아카이브
- 보안: Security Group 최소화, KMS, Secrets Manager, IAM 최소권한

```
┌───────────────┐    ┌────────────────────────────────────────────┐
│   Client      │ -> │  GiftPoint API Server (Spring Boot)         │
└───────────────┘    └────────────────────────────────────────────┘
                                               │
                                      ┌────────▼──────────────────────────────┐
                                      │  GiftPoint API Server (Spring Boot)  │
                                      └───┬─────────┬─────────────────────────┘
                                          │         │
                              Lua 선차감  │         │  트랜잭션/조회
                                          │         │
                                  ┌───────▼───┐   ┌──▼──────────┐
                                  │  Redis    │   │   RDS       │
                                  │(ElastiCache)│ │ (MySQL)    │
                                  └───────────┘   └─────────────┘
                                           
                                      이벤트 발행
                                          │
                                  ┌───────▼───────┐
                                  │     MSK       │
                                  │   (Kafka)     │
                                  └───────────────┘

                       ┌────────────────────────────────┐
                       │  Batch/Scheduler (Spring Batch │
                       │                                │
                       └───────────┬─────────┬──────────┘
                                   │         │
                          만료 반영(DB)   캐시 Invalidate
                                   │         │
                             ┌─────▼───┐   ┌─▼─────┐
                             │   RDS   │   │ Redis │
                             └─────────┘   └───────┘
```

## 본 프로젝트 구현(간소화)
- 스트리밍: Kafka 미구현 → @Async 비동기 처리로 대체
- 배치: Spring Batch 대신 @Scheduled(cron) 사용
- Redis: 선차감(Lua 원자 차감), Cache-Aside, 취소시 DB우선 + 캐시 무효화
- 만료 경합 정책: 최종 DB 검증 실패 시 주문 취소 + Redis 보정 + 사용자 안내

## 데이터/캐시 전략
- 잔액 키: `point:balance:{mem_no}` (String, TTL 24h)
- 조회: Cache-Aside (MISS 시 DB→SETEX)
- 사용(차감): Lua 스크립트로 원자적 차감 → 비동기로 DB 반영 → 실패 시 Redis 보정(INCRBY) + 재시도
- 취소: DB 우선 처리 → 성공 시 캐시 삭제(Invalidate)
- 적립: DB 성공 후 캐시가 있으면 INCRBY, 없으면 무시(다음 조회 시 채움)

## 만료 처리 시나리오
- Prod: Spring Batch(또는 EKS CronJob)로 만료 포인트 스캔 → DB에서 만료 반영 → 해당 회원 캐시 무효화
- Project: @Scheduled로 동일 로직 수행

### 만료 경합 예외
- 상황: 만료 배치가 Redis 무효화하기 전에 주문(포인트 사용)이 도착
- 대응 원칙: DB 최종 검증(진실 원칙)
  1) Redis 차감 성공 후에도, DB 반영 시 인스턴스 만료/잔액 검증 필수
  2) 검증 실패(만료/잔액부족)면 거래 실패 처리(롤백) + Redis 보정(INCRBY) + 사용자 안내
- 보완안(선제 인밸리데이트): 만료 시각 T 이전 Δ(예: 5분)부터 해당 인스턴스가 포함된 회원 캐시를 미리 삭제
  - 장점: 경합 감소
  - 단점: T-Δ~T 동안 Cache Miss 증가(성능 약간 저하)

권장: DB 최종 검증은 항상 수행, 트래픽 특성 따라 Δ-선제 인밸리데이트 옵션 적용

## 경합 시 주문 취소 정책 (실무 권장)
비동기 처리 중 DB 최종 검증에서 아래 조건이 발생하면 단순/안전하게 "주문 취소"로 처리합니다.

- 조건: 주문시각 ≤ expired_at 검증에서 인스턴스가 만료됐거나, 사용액 > DB 기준 잔액

처리 절차:
1) 주문 상태 전이: 결제 차단 또는 주문 취소
2) Redis 보정: 선차감했던 잔액을 INCRBY로 복구
3) 이력 기록: `point_tx_history`에 실패 사유(예: INSUFFICIENT_AFTER_EXPIRE) 남김
4) 사용자 응답: "포인트 만료/잔액 부족으로 결제 실패" 메시지 반환(대체 결제 유도)

보완(선택): 만료 Δ분 전 선제 Invalidate로 레이스 확률 감소. 빈도/성능을 보고 운영에서 조정

운영 가이드:
- 멱등키: (order_id + tx_type)로 중복 처리 방지
- 모니터링: 해당 실패 케이스 발생 건수 지표화(임계 초과 시 Δ 조정)
- SLA/UX: 실패를 빠르게 응답, 대체 수단 안내

## 이벤트 처리 (Prod vs Project)
- Prod: 트랜잭셔널 아웃박스 + Debezium → MSK 발행 → 다수 컨슈머(정산/리포팅/알림)
- Project: 서비스 계층에서 @Async로 비동기 DB 반영/후속 작업 수행

## 시퀀스 다이어그램 (핵심 흐름)

### 포인트 사용(Use)
```
Client → API: POST /points/use
API → Redis(Lua): GET+검증+DECRBY (원자)
alt 차감 실패
  API → Client: 잔액 부족
else 차감 성공
  API → Async Worker: DB 반영 요청
  Async → DB: point_instance 차감, point_tx_history 기록, point_balance 갱신
  alt DB 검증 실패(만료/잔액 모순)
    Async → Redis: INCRBY 보정
    Async → API/Client: 거래 실패
  else 성공
    Async → OK
  end
  API → Client: 처리 수락(최종 결과 비동기 반영)
end
```

### 포인트 취소(Use Cancel)
```
Client → API: POST /points/cancel
API → DB: 원본 거래/인스턴스 조회, 만료여부/복원/신규적립 처리
API → Redis: DEL point:balance:{mem_no} (Invalidate)
API → Client: OK
```

### 포인트 만료(Expire)
```
Scheduler(@Scheduled) → DB: 만료 대상 스캔
Scheduler → DB: 만료 반영(사용불가 처리, 잔액 0 or 상태 플래그)
Scheduler → Redis: DEL point:balance:{mem_no}
```

## 장애/정합성
- Redis 장애: DB Fallback(잔액 FOR UPDATE 조회)로 처리, 성능 저하 허용
- 비동기 실패: 재시도 큐, 실패 누적 알림, 수동 보정 툴
- 불일치 검증: 야간 배치로 `point_balance` ↔ SUM(point_instance.point_balance) 비교, 자동 보정/알림

## 스키마/인덱스 상응성
- 사용 조회 최적화: point_instance (mem_no, point_type DESC, expired_at ASC, point_balance)
- 취소 최적화(커버링): point_tx_history (order_id, tx_type, point_no, amount)

## 운영 파라미터(예시)
- Redis TTL: 24h
- 선제 인밸리데이트 Δ: 5분(트래픽/성능에 맞춰 조정)
- 재시도 정책: 지수 백오프(최대 N회), DLQ 이동

## 요약
- Redis 선차감 + DB 최종 검증으로 성능/정합성 균형
- 만료 경합은 DB 최종 검증으로 안전 처리, 필요 시 선제 인밸리데이트 보완
- Prod는 MSK/Batch, Project는 Async/Scheduled로 현실적 구현
