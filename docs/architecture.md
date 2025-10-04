# 포인트 시스템 아키텍처

## 🎯 목표
- **고성능 포인트 시스템**: Redis 기반 실시간 잔액 관리
- **데이터 일관성**: Write-Through + Cache-Aside 하이브리드 패턴
- **확장 가능한 설계**: AWS 기반 프로덕션 준비 아키텍처

## 🏗️ 시스템 구성 (프로덕션 상정)

### 네트워크 및 보안
- **VPC**: 공용/사설 서브넷 분리
- **NAT Gateway**: 아웃바운드 트래픽 제어
- **Security Group**: 최소 권한 원칙
- **KMS**: 데이터 암호화
- **Secrets Manager**: 민감 정보 관리

### 애플리케이션 계층
- **ALB**: 로드 밸런싱 및 SSL 종료
- **ECS Fargate**: 서버리스 컨테이너 기반 API 서버
- **Spring Batch**: ECS Fargate에서 실행되는 배치 작업
- **Auto Scaling**: 트래픽 기반 자동 확장

### 데이터 계층
- **RDS MySQL**: Multi-AZ 고가용성 DB
- **ElastiCache Redis**: 클러스터 모드 캐시
- **S3**: 로그 아카이브 및 백업

### 모니터링 및 관측성
- **CloudWatch**: 메트릭 및 로그 수집
- **X-Ray**: 분산 추적
- **ALB Access Log**: 트래픽 분석

## 📊 아키텍처 다이어그램

```
┌─────────────────┐    ┌──────────────────────────────────────────────┐
│     Client      │ -> │              ALB (Load Balancer)             │
└─────────────────┘    └──────────────────┬───────────────────────────┘
                                          │
                       ┌──────────────────▼───────────────────────────┐
                       │         ECS Fargate (API + Batch)           │
                       │      - Spring Boot 3 + Java 21              │
                       │      - Virtual Threads                      │
                       │      - Redis Write-Through                  │
                       └─────────┬─────────────────┬──────────────────┘
                                 │                 │
                    Write-Through│                 │Cache-Aside + 트랜잭션
                                 │                 │
                    ┌────────────▼───┐      ┌──────▼──────────────┐
                    │ ElastiCache    │      │    RDS MySQL        │
                    │   (Redis)      │      │   (Multi-AZ)        │
                    │ - Cluster Mode │      │ - 포인트 데이터        │
                    │ - 잔액 캐시      │      │ - 트랜잭션 이력        │
                    │ - 분산 락       │      │ - 파티셔닝 지원        │
                    └────────────────┘      └─────────────────────┘
                                                      │
                       ┌──────────────────────────────┴─────────────────┐
                       │         Batch/Scheduler                        │
                       │    - 만료 포인트 정리 (@Scheduled)                 │
                       │    - 데이터 정합성 검증                            │
                       │    - 캐시 무효화                                  │
                       └────────────────────────────────────────────────┘
```

## 🔄 데이터 플로우 전략

### 1. Write-Through 패턴 (포인트 변경)
```java
@Transactional
public EarnPointResponse earnPoint(EarnPointRequest request) {
    // 1. DB 트랜잭션 처리
    PointInstance pointInstance = createPointInstance(request);
    PointTxHistory txHistory = createTxHistory(request);
    
    // 2. Redis Write-Through (트랜잭션 성공 후)
    redisService.setMemberBalance(memberNumber, newBalance);
    
    return response;
}
```

### 2. Cache-Aside 패턴 (잔액 조회)
```java
public Long getMemberPointBalance(Long memberNumber) {
    // 1. Redis 조회 시도
    Long cachedBalance = redisService.getMemberBalance(memberNumber);
    
    if (cachedBalance != null) {
        return cachedBalance; // Cache Hit
    }
    
    // 2. DB에서 실시간 계산
    Long dbBalance = calculateBalanceFromDB(memberNumber);
    
    // 3. Redis 캐시 저장
    redisService.setMemberBalance(memberNumber, dbBalance);
    
    return dbBalance;
}
```

## 🚀 핵심 기능 플로우

### 포인트 적립 (Earn)
```
Client → API: POST /api/points/earn
API → Validation: 적립 금액 및 한도 검증
API → DB Transaction: 
  - PointInstance 생성
  - PointTxHistory 기록
  - 사후 트리밍 (한도 초과 시)
API → Redis: Write-Through 잔액 업데이트
API → Client: 적립 완료 응답
```

### 포인트 사용 (Use)
```
Client → API: POST /api/points/use
API → Redis: Cache-Aside 잔액 조회
API → DB Transaction:
  - 사용 가능한 PointInstance 조회 (우선순위)
  - PointInstance 차감
  - PointTxHistory 기록
API → Redis: Write-Through 잔액 업데이트
API → Client: 사용 완료 응답
```

### 포인트 취소 (Cancel)
```
Client → API: POST /api/points/cancel
API → DB Transaction:
  - 원본 거래 검증
  - PointInstance 복원/생성
  - PointTxHistory 기록
API → Redis: Write-Through 잔액 업데이트
API → Client: 취소 완료 응답
```

## ⏰ 배치 처리 시스템 (ECS Fargate)

> **현재 구현**: `@Scheduled` 어노테이션 기반 (개발/테스트 환경)  
> **프로덕션 아키텍처**: Spring Batch + ECS Fargate (실제 운영 환경)

### 현재 구현 (@Scheduled)
```java
@Scheduled(cron = "0 0 * * * *") // 1시간마다 실행
public void cleanupExpiredPoints() {
    // 만료된 포인트 정리 로직
    pointInstanceRepository.deleteExpiredPoints();
    log.info("만료된 포인트 정리 완료");
}
```

### 프로덕션 아키텍처 (Spring Batch + ECS Fargate)

#### ECS Fargate 기반 배치 실행
```yaml
# ECS Task Definition
{
  "family": "point-batch-task",
  "networkMode": "awsvpc",
  "requiresCompatibilities": ["FARGATE"],
  "cpu": "256",
  "memory": "512",
  "containerDefinitions": [
    {
      "name": "point-batch",
      "image": "ms-giftpoint:latest",
      "command": ["java", "-jar", "app.jar"],
      "args": ["--spring.batch.job.names=cleanupExpiredPointsJob"]
    }
  ]
}
```

### Cron Job 스케줄링
```yaml
# ECS Scheduled Task
{
  "scheduleExpression": "cron(0 0 * * * *)",  # 매시간 실행
  "targetArn": "arn:aws:ecs:region:account:task-definition/point-batch-task",
  "roleArn": "arn:aws:iam::account:role/ecsTaskExecutionRole"
}
```

### 만료 포인트 정리 배치
```java
@Configuration
@EnableBatchProcessing
public class PointBatchConfig {
    
    @Bean
    public Job cleanupExpiredPointsJob() {
        return jobBuilderFactory.get("cleanupExpiredPointsJob")
            .incrementer(new RunIdIncrementer())
            .start(cleanupExpiredPointsStep())
            .build();
    }
    
    @Bean
    public Step cleanupExpiredPointsStep() {
        return stepBuilderFactory.get("cleanupExpiredPointsStep")
            .<PointInstance, PointInstance>chunk(1000)
            .reader(expiredPointsReader())
            .processor(expiredPointsProcessor())
            .writer(expiredPointsWriter())
            .build();
    }
}
```

### 데이터 정합성 검증 배치
```java
@Bean
public Job checkDataIntegrityJob() {
    return jobBuilderFactory.get("checkDataIntegrityJob")
        .incrementer(new RunIdIncrementer())
        .start(checkDataIntegrityStep())
        .build();
}
```

### 배치 작업 종류

#### 현재 구현 (@Scheduled)
- **만료 포인트 정리**: 매시간 실행 (`@Scheduled(cron = "0 0 * * * *")`)
- **데이터 정합성 검증**: 수동 실행 (API 엔드포인트)
- **캐시 무효화**: 필요 시 수동 실행

#### 프로덕션 아키텍처 (Spring Batch + ECS Fargate)
- **만료 포인트 정리**: 매시간 실행 (EventBridge Cron)
- **데이터 정합성 검증**: 매일 새벽 1시 (EventBridge Cron)
- **통계 수집**: 매일 새벽 2시 (EventBridge Cron)
- **캐시 무효화**: 필요 시 수동 실행 (ECS Task)

## 🛡️ 장애 대응 및 복구

### Redis 장애 시나리오
```java
public Long getMemberPointBalance(Long memberNumber) {
    try {
        // Redis 조회 시도
        return redisService.getMemberBalance(memberNumber);
    } catch (RedisConnectionException e) {
        // Fallback: DB에서 직접 계산
        log.warn("Redis 연결 실패, DB Fallback 사용: {}", memberNumber);
        return calculateBalanceFromDB(memberNumber);
    }
}
```

### 데이터 불일치 복구
```java
@EventListener
public void handleDataInconsistency(DataInconsistencyEvent event) {
    // 1. 영향받은 회원 식별
    // 2. DB 기준으로 Redis 재계산
    // 3. 관리자 알림
    // 4. 복구 로그 기록
}
```

## 📈 성능 최적화 전략

### 1. Virtual Threads 활용
- **동시성 처리**: Java 21 Virtual Threads로 대량 요청 처리
- **메모리 효율성**: 기존 대비 1000배 메모리 효율
- **I/O 최적화**: DB/Redis 대기 시간 최소화

### 2. 인덱스 최적화
```sql
-- 포인트 사용 시 최적화
CREATE INDEX idx_point_instance_use 
ON point_instance(mem_no, point_type ASC, expired_at ASC, point_balance);

-- 만료 포인트 조회 최적화
CREATE INDEX idx_point_instance_expired 
ON point_instance(expired_at, point_balance);

-- 거래 이력 조회 최적화
CREATE INDEX idx_point_tx_history_order 
ON point_tx_history(order_id, tx_type, tx_order);
```

### 3. 캐시 전략
- **적절한 TTL**: 회원별 최대 한도 1시간 TTL
- **캐시 워밍업**: 주요 회원 사전 로딩
- **배치 무효화**: 만료 처리 시 선택적 캐시 클리어

## 🔍 모니터링 및 알람

### 핵심 메트릭
```yaml
# 성능 메트릭
- api.response.time: <100ms (95th percentile)
- cache.hit.rate: >95%
- db.connection.pool.usage: <80%

# 비즈니스 메트릭
- point.earn.count: 일일 적립 건수
- point.use.count: 일일 사용 건수
- point.expire.count: 일일 만료 건수

# 시스템 메트릭
- redis.memory.usage: <80%
- db.cpu.utilization: <70%
- virtual.threads.count: 모니터링
```

### 알람 설정
```yaml
# 긴급 알람
- redis.connection.failure: 즉시
- db.connection.failure: 즉시
- data.integrity.violation: 즉시

# 경고 알람
- cache.hit.rate < 90%: 10분 지연
- api.response.time > 200ms: 5분 지연
- error.rate > 1%: 5분 지연
```

## 🔒 동시성 제어 전략 (멀티 디바이스 대응)

### AOP 기반 분산 락
**여러 디바이스에서 동시 포인트 작업 시 안전한 처리를 보장합니다.**

```java
// SpEL 키 표현식을 제거하고, AOP에서 첫 번째 파라미터로부터 회원번호를 추출함
@DistributedLock(
    lockTimeoutSeconds = 10,
    waitTimeoutSeconds = 5,
    failureMessage = "포인트 처리 중입니다. 잠시 후 다시 시도해주세요."
)
public EarnPointResponse earnPoint(EarnPointRequest request) {
    // 회원별 순차 처리 보장
}
```

**특징 (최종 적용):**
- **파라미터 인트로스펙션 기반 락 키**: AOP가 메서드 첫 파라미터에서 회원번호를 추출하여 키 생성
- **회원별 격리**: 다른 회원은 동시 처리 가능, 같은 회원은 순차 처리
- **자동 락 관리**: AOP가 락 획득/해제 자동 처리
- **간결한 사용성**: 어노테이션에 락 키(SpEL) 지정 불필요

### 단순한 아키텍처
**Redis 분산 락만으로 모든 동시성 문제 해결**

```java
// Redis 분산 락으로 회원별 순차 처리 보장 (SpEL 키 제거)
@DistributedLock
public EarnPointResponse earnPoint(EarnPointRequest request) {
    // 1. DB 트랜잭션으로 데이터 일관성 보장
    // 2. 단순 Redis SET으로 캐시 업데이트
    // 3. 추가 동시성 제어 불필요
}
```

**제거된 복잡성:**
- ❌ 낙관적 락 (@Version): Redis 분산 락으로 대체
- ❌ Redis Lua 스크립트: 분산 락으로 원자성 보장
- ❌ SpEL 기반 키 지정: AOP가 파라미터에서 회원번호 자동 추출
- ❌ 복잡한 예외 처리: 단순한 에러 메시지로 충분

### Redis 잔액 캐시 TTL
- Write-Through로 저장하는 회원 잔액 키(`member:balance:{memberNumber}`)에 **짧은 TTL(예: 10분)** 적용
- 과거 실행 이력으로 키가 과도히 누적되는 문제를 완화
- Cache-Aside 미스 시 DB 합산 후 TTL 포함 재적재

### 우리가 AOP 기반 분산 락을 선택한 이유
- **요구사항 적합성**: 핵심 충돌 도메인은 "동일 회원 동시 요청"이며, 회원 단위 직렬화만으로 충분합니다. Redis 분산 락이 정확히 이 문제를 해결합니다.
- **단순성/가독성**: 어노테이션 한 줄로 적용(AOP) → 서비스 코드 복잡도 최소화, 유지보수 용이.
- **운영 안정성**: 락 획득/해제, 타임아웃, 실패 메시지를 일관되게 관리. 추가적인 재시도/보상 로직 부담이 낮음.
- **비용 대비 효율**: 낙관적 락(@Version), Redis Lua 스크립트, 2PC 등의 고비용/복잡 대안 없이도 충분한 일관성/직렬화 달성.
- **확장성**: 회원 수/요청 수가 증가해도 “동일 회원”만 직렬화하므로, 전체 시스템 병렬성은 유지.
- **호환성**: 기존 MVC/블로킹 생태계 및 JPA/트랜잭션 모델과 충돌 없이 자연스럽게 동작. Virtual Threads와도 잘 어울림.

비교 요약
- ❌ 낙관적 락: 충돌 빈도가 높을수록 재시도/실패비용 증가, 코드 복잡도 상승
- ❌ Redis Lua: 트랜잭션 경계(DB+Redis) 일관 적용이 어려워 운영/디버깅 난이도 상승
- ❌ 이벤트/비동기 보상: 요구사항 대비 과도한 복잡성, 관측성/추적성 비용 증가
- ✅ AOP 분산 락: 요구 적합성+단순성+운영성 균형이 최적

### 동시성 문제 해결 시나리오

#### 문제 상황: 두 디바이스에서 동시 포인트 사용
```
Device A: 1000원 사용 요청
Device B: 800원 사용 요청 (동시)
현재 잔액: 1500원
```

#### 기존 방식 (문제)
```
1. A: 잔액 1500원 조회 ✓
2. B: 잔액 1500원 조회 ✓ (동시)
3. A: 1000원 차감 → 잔액 500원
4. B: 800원 차감 → 잔액 -300원 ❌ (음수 잔액!)
```

#### AOP 분산 락 방식 (해결)
```
1. A: 분산 락 획득 ✓
2. B: 분산 락 대기... ⏳
3. A: 1000원 차감 완료 → 잔액 500원
4. A: 분산 락 해제
5. B: 분산 락 획득 ✓
6. B: 잔액 부족으로 실패 ✓ (안전한 처리)
```

## 🔧 운영 가이드

### 배포 전략
```bash
# Blue-Green 배포
1. 새 버전을 Green 환경에 배포
2. Health Check 통과 확인
3. ALB 트래픽을 Green으로 전환
4. Blue 환경 모니터링 후 제거
```

### 캐시 관리
```bash
# 캐시 워밍업
curl -X POST http://localhost:8080/api/points/cache/warmup

# 전체 캐시 클리어
curl -X DELETE http://localhost:8080/api/points/cache/all

# 특정 회원 캐시 클리어
curl -X DELETE http://localhost:8080/api/points/cache/member/1
```

### 데이터 백업
```bash
# RDS 자동 백업: 7일 보관
# Redis 스냅샷: 일일 백업
# 트랜잭션 로그: S3 아카이브
```

## 🎯 확장성 고려사항

### 수평 확장
- **API 서버**: ECS Fargate Auto Scaling
- **Redis**: ElastiCache 클러스터 모드
- **DB**: Read Replica 추가
- **배치 작업**: ECS Fargate 스케일링

### 수직 확장
- **인스턴스 타입**: 트래픽에 따른 스케일업
- **커넥션 풀**: 동적 조정
- **메모리 할당**: JVM 튜닝

## 📋 요약

### 현재 구현 (개발/테스트 환경)
- **하이브리드 캐싱**: Write-Through + Cache-Aside
- **Virtual Threads**: Java 21 기반 고성능 동시성
- **분산 락**: Redis 기반 회원별 동시성 제어
- **데이터 일관성**: DB 우선, Redis 보조 전략
- **자동 복구**: 장애 시 Fallback 메커니즘
- **배치 처리**: `@Scheduled` 어노테이션 기반

### 프로덕션 아키텍처 (실제 운영 환경)
- **하이브리드 캐싱**: Write-Through + Cache-Aside
- **Virtual Threads**: Java 21 기반 고성능 동시성
- **분산 락**: Redis 기반 회원별 동시성 제어
- **데이터 일관성**: DB 우선, Redis 보조 전략
- **자동 복구**: 장애 시 Fallback 메커니즘
- **배치 처리**: Spring Batch + ECS Fargate + EventBridge

### 기술 스택

#### 현재 구현 (개발/테스트 환경)
- **Backend**: Spring Boot 3, Java 21, Virtual Threads
- **Database**: H2 (개발), MySQL (테스트)
- **Cache**: Redis (Docker Compose)
- **Infrastructure**: 로컬 개발 환경
- **Batch**: `@Scheduled` 어노테이션
- **Monitoring**: Micrometer, Actuator

#### 프로덕션 아키텍처 (실제 운영 환경)
- **Backend**: Spring Boot 3, Java 21, Virtual Threads
- **Database**: MySQL (RDS Multi-AZ)
- **Cache**: Redis (ElastiCache Cluster)
- **Infrastructure**: AWS ECS Fargate, ALB
- **Batch**: Spring Batch (ECS Fargate Cron Jobs)
- **Monitoring**: CloudWatch, X-Ray, Micrometer

### 운영 우수성
- **자동화**: 배치 처리 및 모니터링
- **확장성**: 트래픽 증가에 대응 가능
- **안정성**: 장애 대응 및 복구 전략
- **관측성**: 상세한 메트릭 및 알람

## 🚀 향후 개선 방향

### 1. RedLock 분산락 도입
**현재 Redis 분산 락의 한계를 극복하기 위한 고가용성 솔루션**

```java
// RedLock 구현 예시
public class RedLockService {
    private final List<RedisTemplate<String, String>> redisInstances;
    
    public boolean tryRedLock(String resource, String value, long expireTime) {
        int successCount = 0;
        for (RedisTemplate<String, String> redis : redisInstances) {
            if (redis.opsForValue().setIfAbsent(resource, value, Duration.ofMillis(expireTime))) {
                successCount++;
            }
        }
        return successCount >= (redisInstances.size() / 2 + 1);
    }
}
```

**장점:**
- **고가용성**: 일부 Redis 장애 시에도 락 유지
- **분산 환경**: 여러 Redis 인스턴스에 분산 락 설정
- **안정성**: 네트워크 분할 상황에서도 안전

**적용 시점:**
- Redis 클러스터 환경 도입 시
- 99.99% 이상의 고가용성 요구 시
- 금융 거래 수준의 중요도가 필요한 경우

### 2. Redis 클러스터 구성
**현재 단일 Redis 인스턴스의 SPOF(Single Point of Failure) 해결**

```yaml
# Redis 클러스터 설정 예시
spring:
  redis:
    cluster:
      nodes:
        - redis-node-1:6379
        - redis-node-2:6379
        - redis-node-3:6379
      max-redirects: 3
```

**장점:**
- **고가용성**: 노드 장애 시 자동 페일오버
- **확장성**: 수평적 확장 가능
- **성능**: 샤딩을 통한 성능 향상

### 3. 만료일 기준 파티셔닝
**대용량 포인트 데이터의 성능 최적화를 위한 파티셔닝 전략**

#### 파티셔닝 우선순위

**1순위: point_tx_history (최우선)**
- **데이터 증가율**: 가장 빠름 (모든 거래 기록)
- **데이터 크기**: 가장 큼 (상세한 거래 이력)
- **쿼리 패턴**: 시간 범위 조회가 대부분
- **보관 기간**: 7년 이상 (법적 요구사항)

**2순위: point_instance**
- **데이터 증가율**: 중간 (적립 시에만 생성)
- **데이터 크기**: 중간 (인스턴스 정보)
- **쿼리 패턴**: 만료일 기준 조회
- **보관 기간**: 5년 (포인트 만료 후)

#### 파티셔닝 전략

**PostgreSQL 파티셔닝 예시:**
```sql
-- point_tx_history 월별 파티셔닝
CREATE TABLE point_tx_history (
    tx_no BIGSERIAL,
    mem_no BIGINT NOT NULL,
    point_no BIGINT,
    tx_type VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    order_id VARCHAR(50),
    created_at TIMESTAMP NOT NULL,
    PRIMARY KEY (tx_no, created_at)
) PARTITION BY RANGE (created_at);

-- 월별 파티션 생성
CREATE TABLE point_tx_history_2024_01 PARTITION OF point_tx_history
FOR VALUES FROM ('2024-01-01') TO ('2024-02-01');

CREATE TABLE point_tx_history_2024_02 PARTITION OF point_tx_history
FOR VALUES FROM ('2024-02-01') TO ('2024-03-01');

-- point_instance 월별 파티셔닝
CREATE TABLE point_instance (
    point_no BIGSERIAL,
    mem_no BIGINT NOT NULL,
    point_type VARCHAR(20) NOT NULL,
    point_init_balance BIGINT NOT NULL,
    point_balance BIGINT NOT NULL,
    order_id VARCHAR(50),
    created_at TIMESTAMP NOT NULL,
    expired_at TIMESTAMP NOT NULL,
    PRIMARY KEY (point_no, expired_at)
) PARTITION BY RANGE (expired_at);

-- 월별 파티션 생성 (만료일 기준)
CREATE TABLE point_instance_2024_01 PARTITION OF point_instance
FOR VALUES FROM ('2024-01-01') TO ('2024-02-01');
```

**MySQL 파티셔닝 예시:**
```sql
-- MySQL 파티셔닝
CREATE TABLE point_tx_history (
    tx_no BIGINT AUTO_INCREMENT,
    mem_no BIGINT NOT NULL,
    point_no BIGINT,
    tx_type VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    order_id VARCHAR(50),
    created_at TIMESTAMP NOT NULL,
    PRIMARY KEY (tx_no, created_at)
) PARTITION BY RANGE (YEAR(created_at) * 100 + MONTH(created_at)) (
    PARTITION p202401 VALUES LESS THAN (202402),
    PARTITION p202402 VALUES LESS THAN (202403),
    PARTITION p202403 VALUES LESS THAN (202404)
);
```

#### 파티셔닝 장점
- **쿼리 성능**: 파티션 프루닝으로 스캔 범위 최소화
- **관리 효율성**: 오래된 파티션 아카이빙/삭제
- **백업 최적화**: 활성 파티션만 백업
- **인덱스 효율성**: 파티션별 인덱스 관리
- **병렬 처리**: 파티션별 병렬 쿼리 실행

#### 적용 시점
- **point_tx_history**: 연간 1억 건 이상
- **point_instance**: 연간 5000만 건 이상
- **쿼리 성능 저하** 감지 시
- **디스크 공간 부족** 시

### 4. 분산락 vs 분산락 비교

| 구분 | 현재 (Redis 분산 락) | 향후 (RedLock 분산락) |
|------|-------------------|---------------------|
| **Redis 인스턴스** | 단일 | 다중 (3개 이상) |
| **가용성** | Redis 장애 시 락 손실 | 일부 장애 시에도 락 유지 |
| **복잡도** | 단순 | 복잡 |
| **성능** | 높음 | 중간 |
| **비용** | 낮음 | 높음 |
| **적용 시점** | 현재 | 고가용성 요구 시 |