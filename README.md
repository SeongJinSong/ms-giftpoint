# MS GiftPoint - 무료 포인트 시스템 API

## 📋 프로젝트 개요

사용자의 포인트 적립, 사용, 취소 등의 기능을 제공하는 포인트 시스템 API입니다.  
1원 단위까지 정확한 포인트 추적과 우선순위 기반 사용 정책을 지원합니다.

## 🛠️ 기술 스택

- **Java 21** (Virtual Threads, Pattern Matching)
- **Spring Boot 3.2.0** (Problem Details, Observability)
- **Spring Data JPA**
- **H2 Database** (TCP 모드)
- **Redis** (캐싱)
- **Kafka** (비동기 처리)
- **Micrometer** (메트릭 수집)
- **Spring AOP** (관점 지향 프로그래밍)
- **Gradle 8.x**
- **Lombok**

## 🚀 빌드 및 실행 방법

### 1. 프로젝트 클론
```bash
git clone <repository-url>
cd ms-giftpoint
```

### 2. Docker Compose로 인프라 실행 (권장)
```bash
# Redis, Kafka, Zookeeper 실행
docker-compose up -d

# 실행 상태 확인
docker-compose ps

# 로그 확인
docker-compose logs -f
```

### 3. Gradle 빌드
```bash
# 의존성 다운로드 및 빌드
./gradlew build

# 또는 Windows의 경우
gradlew.bat build
```

### 4. 애플리케이션 실행
```bash
# Gradle을 통한 실행
./gradlew bootRun

# 또는 JAR 파일 실행
java -jar build/libs/ms-giftpoint-1.0.0.jar
```

### 5. 애플리케이션 접속
- **API 서버**: http://localhost:8080
- **H2 콘솔**: http://localhost:8080/h2-console
  - JDBC URL: `jdbc:h2:tcp://localhost:9093/mem:giftpoint`
  - Username: `sa`
  - Password: (비어있음)

### 6. Docker 서비스 접속
- **Redis**: localhost:6379
- **Kafka**: localhost:9092
- **Kafka UI**: http://localhost:8082 (Kafka 관리 도구)
- **Redis Commander**: http://localhost:8081 (Redis 관리 도구)

### 7. 외부 DB 도구로 접속
H2 TCP 서버가 포트 9093에서 실행되므로 외부 DB 도구로 접속 가능합니다:

**JDBC 연결 정보:**
- **JDBC URL**: `jdbc:h2:tcp://localhost:9093/mem:giftpoint`
- **Driver Class**: `org.h2.Driver`
- **Username**: `sa`
- **Password**: (비어있음)

**지원하는 도구:**
- IntelliJ IDEA Database Tool
- DBeaver
- DataGrip
- SQuirreL SQL Client
- 기타 JDBC 지원 도구

## 📚 API 엔드포인트

### Spring Boot Actuator (모니터링)
- `GET /actuator/health` - 애플리케이션 상태 확인
- `GET /actuator/info` - 애플리케이션 정보
- `GET /actuator/metrics` - 메트릭 목록
- `GET /actuator/prometheus` - Prometheus 메트릭 (Prometheus 형식)
- `GET /actuator/httptrace` - HTTP 요청 추적

### 포인트 관리 API (구현 완료)
- `POST /api/points/earn` - 포인트 적립
- `POST /api/points/earn/cancel` - 포인트 적립 취소
- `POST /api/points/use` - 포인트 사용
- `POST /api/points/use/cancel` - 포인트 사용 취소

### 설계 문서
- **ERD**: `docs/erd.md` - 데이터베이스 설계
- **Redis 전략**: `docs/redis.md` - 캐싱 전략
- **아키텍처**: `docs/architecture.md` - AWS 아키텍처

## 🗄️ 데이터베이스 스키마

### 주요 엔티티 (구현 완료)
- **point_balance** - 회원별 포인트 잔액
- **point_instance** - 개별 포인트 인스턴스 (생명주기 관리)
- **point_tx_history** - 포인트 거래 이력 (1원 단위 추적)
- **point_config** - 시스템 설정 (Key-Value)

## 📋 핵심 기능

### 1. 포인트 적립 ✅
- 1원 ~ 10만원 범위 내 적립 가능 (설정 가능)
- 개인별 최대 보유 금액 제한 (설정 가능)
- MANUAL/NORMAL 포인트 타입 구분
- 만료일 설정 (1일 ~ 5년, 설정 가능)
- 1원 단위 정확한 추적

### 2. 포인트 사용 ✅
- 주문 시에만 사용 가능
- **MANUAL 포인트 우선 사용**
- **만료일 짧은 순서로 사용**
- 주문별 사용 내역 상세 추적
- 여러 포인트에서 차감 시 내역 반환

### 3. 포인트 취소 ✅
- **적립 취소**: 사용되지 않은 경우만 가능
- **사용 취소**: 전체/부분 취소 가능
- **만료된 포인트 취소 시 신규 적립 처리**
- 역순으로 취소 (최근 사용부터)

## 🔧 개발 환경 설정

### IDE 설정
- IntelliJ IDEA 또는 Eclipse 권장
- Java 21 SDK 설정
- Lombok 플러그인 설치

### 환경 변수
```bash
# 개발 환경
SPRING_PROFILES_ACTIVE=dev

# 운영 환경
SPRING_PROFILES_ACTIVE=prod
```

## 📝 개발 현황

### ✅ 완료된 기능
- [O] Java 21, Spring Boot 3.x, H2 환경 구성
- [O] ERD 설계 및 문서화
- [O] AWS 아키텍처 구성도 작성
- [O] 포인트 적립 API 구현
- [O] 포인트 적립 취소 API 구현
- [O] 포인트 사용 API 구현
- [O] 포인트 사용 취소 API 구현
- [O] 통합 테스트 작성 (9개 케이스)
- [O] Redis 캐싱 구현
- [O] Docker Compose 환경 구성
- [O] **Problem Details (RFC 7807)** - 표준화된 에러 응답
- [O] **Observability (Micrometer)** - 메트릭 수집 및 모니터링
- [O] **AOP 기반 메트릭 수집** - 자동화된 성능 모니터링
- [O] **Virtual Threads** - Java 21 경량 스레드 지원
- [O] **Tracing** - 분산 추적 (Zipkin 연동 가능)

### 🔄 향후 계획
- [ ] 동시성 제어 (Optimistic/Pessimistic Lock)
- [ ] 만료 포인트 배치 처리
- [ ] API 문서화 (Swagger/SpringDoc)
- [ ] 성능 테스트
- [ ] 모니터링 및 로깅 강화

## 🧪 테스트 실행

```bash
# 모든 테스트 실행
./gradlew test

# 포인트 서비스 테스트 실행
./gradlew test --tests PointServiceTest

# 특정 테스트 케이스 실행
./gradlew test --tests PointServiceTest.usePoint_ManualFirst
```

### 테스트 커버리지
- ✅ 포인트 적립 성공
- ✅ 포인트 적립 취소 성공/실패
- ✅ 포인트 사용 (MANUAL 우선순위, 만료일 순서)
- ✅ 포인트 사용 취소 (역순 복구, 만료된 포인트 신규 적립)
- ✅ 예외 상황 처리 (잔액 부족, 금액 초과 등)

## 📖 API 사용 예시

### 1. 포인트 적립
```bash
curl -X POST http://localhost:8080/api/points/earn \
  -H "Content-Type: application/json" \
  -d '{
    "memberNumber": 1,
    "amount": 5000,
    "pointType": "NORMAL",
    "expiredAt": "2025-12-31T23:59:59",
    "orderId": "ORDER-001"
  }'
```

**응답 예시:**
```json
{
  "pointNo": 1,
  "memberNumber": 1,
  "amount": 5000,
  "pointType": "NORMAL",
  "expiredAt": "2025-12-31T23:59:59",
  "orderId": "ORDER-001",
  "totalBalance": 5000,
  "createdAt": "2025-10-03T11:54:04.679945"
}
```

### 2. 포인트 적립 취소
```bash
curl -X POST http://localhost:8080/api/points/earn/cancel \
  -H "Content-Type: application/json" \
  -d '{
    "memberNumber": 1,
    "pointNo": 1
  }'
```

### 3. 포인트 사용
```bash
curl -X POST http://localhost:8080/api/points/use \
  -H "Content-Type: application/json" \
  -d '{
    "memberNumber": 1,
    "orderId": "ORDER-002",
    "amount": 3000
  }'
```

### 4. 포인트 사용 취소
```bash
curl -X POST http://localhost:8080/api/points/use/cancel \
  -H "Content-Type: application/json" \
  -d '{
    "memberNumber": 1,
    "orderId": "ORDER-002",
    "amount": 1000
  }'
```

## 🔍 모니터링 및 관찰 가능성

### Prometheus 메트릭 확인
```bash
# 메트릭 조회
curl http://localhost:8080/actuator/prometheus | grep "point_operation"

# 결과 예시:
# point_operation_total{operation="earn",status="success",} 1.0
# point_operation_duration_seconds_count{operation="earn",} 1.0
```

### Problem Details 에러 응답
```bash
# 잘못된 요청 시 RFC 7807 형식 응답
curl -X POST http://localhost:8080/api/points/earn \
  -H "Content-Type: application/json" \
  -H "Accept: application/problem+json" \
  -d '{"memberNumber": 1, "amount": -1000, "pointType": "NORMAL", "expiredAt": "2025-12-31T23:59:59", "orderId": "ORDER-ERROR"}'

# 응답 예시:
{
  "type": "https://api.ms.com/problems/validation",
  "title": "Validation Error",
  "status": 400,
  "detail": "입력값 검증에 실패했습니다",
  "instance": "/api/points/earn",
  "timestamp": "2025-10-03T02:32:47.098792Z",
  "path": "/api/points/earn",
  "errorCode": "VALIDATION_ERROR",
  "fieldErrors": {
    "amount": "적립 금액은 1원 이상이어야 합니다"
  }
}
```

## 🏗️ 아키텍처 특징

### Spring Boot 3 기능 활용
- **Problem Details (RFC 7807)**: 표준화된 에러 응답 형식
- **Observability**: Micrometer 기반 메트릭 수집
- **Virtual Threads**: Java 21 경량 스레드로 성능 향상
- **AOP**: 관점 지향 프로그래밍으로 메트릭 자동 수집

### AOP 기반 메트릭 수집
```java
@PointMetrics(operation = "earn", description = "포인트 적립 작업")
public EarnPointResponse earnPoint(EarnPointRequest request) {
    // 비즈니스 로직만 집중
    // 메트릭 수집은 AOP가 자동 처리
}
```

### 메트릭 종류
- **카운터**: 작업 성공/실패 횟수
- **타이머**: 작업 실행 시간
- **게이지**: 현재 상태 값 (포인트 잔액 등)
- **분포**: 값의 분포 (히스토그램)

## 📄 라이선스

이 프로젝트는 무료 포인트 시스템 개발을 위해 작성되었습니다.
