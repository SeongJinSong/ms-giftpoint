# 무료 포인트 시스템 API

## 📋 프로젝트 개요

사용자의 포인트 적립, 사용, 취소 등의 기능을 제공하는 포인트 시스템 API입니다.  
RESTful API를 통해 포인트 관리 기능을 제공합니다.

## 🛠️ 기술 스택

- **Java 21**
- **Spring Boot 3.2.0**
- **Spring Data JPA**
- **H2 Database** (인메모리)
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
- **API 서버**: http://localhost:8080/api
- **H2 콘솔**: http://localhost:8080/api/h2-console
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

### Spring Boot Actuator
- `GET /api/actuator/health` - 애플리케이션 상태 확인
- `GET /api/actuator` - 사용 가능한 엔드포인트 목록

### 포인트 관리 (설계/전략 문서)
- ERD: `docs/erd.md`
- Redis 전략: `docs/redis.md`
- 아키텍처: `docs/architecture.md`

### 포인트 관리 (엔드포인트 계획)
- `POST /api/points/earn` - 포인트 적립
- `POST /api/points/earn/cancel` - 포인트 적립 취소(사용 이력이 있으면 불가)
- `POST /api/points/use` - 포인트 사용 (Redis Lua 선차감)
- `POST /api/points/use/cancel` - 포인트 사용 취소
- `GET /api/points/balance/{memNo}` - 포인트 잔액 조회

## 🗄️ 데이터베이스 스키마

### 주요 엔티티 (구현 예정)
- **User** - 사용자 정보
- **Point** - 포인트 정보
- **PointTransaction** - 포인트 거래 내역
- **PointUsage** - 포인트 사용 내역

## 📋 핵심 기능

### 1. 포인트 적립
- 1원 ~ 10만원 범위 내 적립 가능
- 개인별 최대 보유 금액 제한
- 관리자 수기 지급 포인트 구분
- 만료일 설정 (1일 ~ 5년)

### 2. 포인트 사용
- 주문 시에만 사용 가능
- 수기 지급 포인트 우선 사용
- 만료일 짧은 순서로 사용
- 주문별 사용 내역 추적

### 3. 포인트 취소
- 적립 취소: 사용되지 않은 경우만 가능
- 사용 취소: 전체/부분 취소 가능
- 만료된 포인트 취소 시 신규 적립 처리
 - 경합 시 주문 취소 정책: 만료/잔액부족이면 주문 취소 + Redis 보정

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

## 📝 개발 계획

- [x] Java 21, Spring Boot 3.x, H2 환경 구성
- [ ] ERD 설계 및 문서화
- [ ] AWS 아키텍처 구성도 작성
- [ ] 포인트 적립 API 구현
- [ ] 포인트 적립 취소 API 구현
- [ ] 포인트 사용 API 구현
- [ ] 포인트 사용 취소 API 구현
- [ ] 단위 테스트 작성
- [ ] 통합 테스트 작성

## 🧪 테스트 실행

```bash
# 모든 테스트 실행
./gradlew test

# 특정 테스트 클래스 실행
./gradlew test --tests "com.musinsa.giftpoint.service.PointServiceTest"
```

## 📄 라이선스

이 프로젝트는 무료 포인트 시스템 개발을 위해 작성되었습니다.
