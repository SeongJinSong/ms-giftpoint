# Redis 기반 잔액 관리 아키텍처

## 🎯 목적
- **포인트 잔액 조회 성능 최적화**: 실시간 잔액 조회 성능 향상
- **데이터 일관성 보장**: Write-Through + Cache-Aside 하이브리드 패턴
- **동시성 제어**: Redis 분산 락으로 회원별 동시성 보장
- **확장성**: 대용량 트래픽 처리 가능한 캐싱 전략

## 🔑 캐시 키 설계

### 회원 잔액 캐시
```
키: member:balance:{mem_no}
타입: String
값: 포인트 잔액 (Long)
TTL: 10분 (짧은 TTL로 키 누적 방지)
예시: member:balance:1 → "15000"
```

### 회원별 최대 보유 한도 캐시
```
키: member:max:{mem_no}
타입: String
값: 최대 보유 가능 포인트 (Long)
TTL: 1시간
예시: member:max:1 → "50000"
```

### 분산 락 키
```
키: lock:member:{mem_no}
타입: String
값: 스레드 식별자 (ThreadName:Timestamp)
TTL: 10초 (자동 만료)
예시: lock:member:1 → "omcat-handler-0:1696320000000"
```

## 🏗️ 캐싱 전략

### 1. Write-Through 패턴 (포인트 변경)
**적용 시점**: 포인트 적립, 사용, 취소 시

```java
// 포인트 변경 시 DB와 Redis 동시 업데이트
@Transactional
public void earnPoint(EarnPointRequest request) {
    // 1. DB 업데이트
    pointInstanceRepository.save(pointInstance);
    pointTxHistoryRepository.save(txHistory);
    
    // 2. Redis Write-Through (트랜잭션 성공 후)
    Long newBalance = currentBalance + earnAmount;
    redisService.setMemberBalance(memberNumber, newBalance);
}
```

**장점**:
- 데이터 일관성 보장
- 캐시 미스 최소화
- 실시간 반영

### 2. Cache-Aside 패턴 (잔액 조회)
**적용 시점**: 포인트 잔액 조회 시

```java
public Long getMemberPointBalance(Long memberNumber) {
    // 1. Redis에서 조회 시도
    Long cachedBalance = redisService.getMemberBalance(memberNumber);
    
    if (cachedBalance != null) {
        return cachedBalance; // Cache Hit
    }
    
    // 2. Cache Miss - DB에서 계산
    Long dbBalance = pointInstanceRepository
        .sumAvailablePointBalanceByMemberNumber(memberNumber);
    
    // 3. Redis에 캐시 저장
    redisService.setMemberBalance(memberNumber, dbBalance);
    
    return dbBalance;
}
```

**장점**:
- 캐시 실패 시 자동 복구
- DB가 진실의 원천 역할
- 유연한 캐시 관리

## 🔄 핵심 플로우

### 1. 포인트 적립 플로우
```
1. 적립 요청
2. DB 트랜잭션 시작
3. PointInstance 생성
4. PointTxHistory 기록
5. 트랜잭션 커밋
6. Redis Write-Through: 잔액 업데이트
```

### 2. 포인트 사용 플로우
```
1. 사용 요청
2. Redis에서 현재 잔액 조회 (Cache-Aside)
3. DB 트랜잭션 시작
4. PointInstance 차감
5. PointTxHistory 기록
6. 트랜잭션 커밋
7. Redis Write-Through: 잔액 업데이트
```

### 3. 포인트 취소 플로우
```
1. 취소 요청
2. DB 트랜잭션 시작
3. PointInstance 복원/생성
4. PointTxHistory 기록
5. 트랜잭션 커밋
6. Redis Write-Through: 잔액 업데이트
```

## 🛠️ Redis 서비스 구현

### RedisService 주요 메서드
```java
@Service
public class RedisService {
    
    // 잔액 조회 (Cache-Aside)
    public Long getMemberBalance(Long memberNumber) {
        String key = "member:balance:" + memberNumber;
        String value = redisTemplate.opsForValue().get(key);
        return value != null ? Long.parseLong(value) : null;
    }
    
    // 잔액 저장 (Write-Through)
    public void setMemberBalance(Long memberNumber, Long balance) {
        String key = "member:balance:" + memberNumber;
        // 짧은 TTL 적용으로 과거 실행 이력으로 인한 키 누적을 방지
        redisTemplate.opsForValue().set(key, balance.toString(), Duration.ofMinutes(10));
    }
    
    // 잔액 삭제 (캐시 무효화)
    public void deleteMemberBalance(Long memberNumber) {
        String key = "member:balance:" + memberNumber;
        redisTemplate.delete(key);
    }
}
```

## 📊 데이터 정합성 보장

### 1. 배치 검증
```java
@Scheduled(fixedRate = 3600000) // 1시간마다
public void checkDataIntegrity() {
    // Redis 잔액 vs DB 계산 잔액 비교
    // 불일치 시 Redis 업데이트
}
```

### 2. 트랜잭션 보장
- DB 트랜잭션 성공 후에만 Redis 업데이트
- 실패 시 Redis 롤백 (캐시 삭제)

### 3. 캐시 무효화 전략
- 설정 변경 시: `@CacheEvict`
- 시스템 오류 시: 수동 캐시 클리어
- 배치 정합성 검증 시: 자동 보정

## 🚀 성능 최적화

### 1. 캐시 히트율 향상
- **Write-Through**: 변경 시 즉시 캐시 업데이트
- **적절한 TTL**: 회원 잔액 10분 TTL, 한도 값은 1시간 TTL
- **배치 예열**: 주요 회원 잔액 사전 로딩

### 2. 메모리 효율성
- **String 타입 사용**: 메모리 효율적
- **압축 없음**: 단순 숫자 값으로 빠른 처리
- **키 네이밍**: 간결하고 일관된 패턴

### 3. 네트워크 최적화
- **Pipeline 사용**: 대량 조회 시
- **Connection Pool**: 안정적인 연결 관리
- **Timeout 설정**: 적절한 응답 시간 보장

## 📈 모니터링 및 알람

### 필수 메트릭
```yaml
# 캐시 성능
- cache.hit.rate: >95%
- cache.miss.count: 모니터링
- redis.response.time: <10ms

# 데이터 정합성
- integrity.check.failures: 0
- cache.invalidation.count: 추적

# 시스템 안정성
- redis.connection.errors: 알람
- redis.memory.usage: 80% 이하
```

### 알람 설정
- **캐시 히트율 < 90%**: 경고
- **Redis 연결 실패**: 즉시 알람
- **데이터 불일치 발견**: 긴급 알람

## 🔧 운영 가이드

### 캐시 워밍업
```bash
# 주요 회원 잔액 사전 로딩
curl -X POST http://localhost:8080/api/points/cache/warmup
```

### 캐시 클리어
```bash
# 전체 잔액 캐시 삭제
curl -X DELETE http://localhost:8080/api/points/cache/balance

# 특정 회원 캐시 삭제
curl -X DELETE http://localhost:8080/api/points/cache/balance/1
```

### 정합성 검증
```bash
# 수동 정합성 체크
curl -X POST http://localhost:8080/api/points/batch/check-integrity
```

## 🎯 요약

### 핵심 특징
- **하이브리드 패턴**: Write-Through + Cache-Aside
- **분산 락**: Redis 기반 회원별 동시성 제어
- **데이터 일관성**: DB 우선, Redis 보조
- **고성능**: 실시간 잔액 조회 최적화
- **안정성**: 배치 검증 및 자동 복구

### 기술적 장점
- **확장성**: Redis 클러스터 지원
- **동시성**: 회원별 격리된 락
- **유지보수성**: 명확한 캐시 전략
- **모니터링**: 상세한 메트릭 제공
- **복구 능력**: 캐시 실패 시 자동 DB 조회

## 🚀 향후 개선 방향

### RedLock 분산락 도입
현재 Redis 분산 락은 단일 Redis 인스턴스에 의존하므로, 고가용성이 필요한 경우 RedLock을 고려할 수 있습니다.

**현재 (Redis 분산 락) vs 향후 (RedLock 분산락)**
- **가용성**: Redis 장애 시 락 손실 vs 일부 장애 시에도 락 유지
- **복잡도**: 단순 vs 복잡
- **성능**: 높음 vs 중간
- **비용**: 낮음 vs 높음

**적용 시점**: Redis 클러스터 환경 도입 시, 99.99% 이상의 고가용성 요구 시