# 무료 포인트 시스템 ERD

## 주요 설계 포인트

### 1. 포인트 인스턴스 개념
- **적립된 포인트를 개별 엔티티로 관리** (point_instance)
- 각 인스턴스는 고유한 생명주기를 가짐 (초기 금액, 현재 잔액, 만료일)
- 만료일 관리를 통해 FIFO 정책 구현

### 2. 포인트 타입 구분
- `NORMAL`: 일반 적립 포인트
- `MANUAL`: 관리자 수기 지급 및 이벤트 포인트 (우선 사용)

### 3. 포인트 추적 (1원 단위)
- `point_tx_history`를 통해 모든 포인트 변동 내역 기록
- `order_id`로 그룹핑하여 어떤 주문에서 어떤 인스턴스를 사용했는지 추적 가능
- 1원 단위까지 정확한 추적 보장

### 4. 수기 지급 포인트 우선 사용
- `point_type`으로 포인트 종류 구분
- 포인트 사용 시 `ORDER BY point_type ASC, expired_at ASC`로 정렬
  - MANUAL > NORMAL 순서로 우선 사용
  - 같은 타입 내에서는 만료일이 짧은 순서로 사용

### 5. 만료일 관리
- 모든 포인트는 반드시 만료일이 존재
- 만료일은 적립일로부터 최소 1일 이상, 최대 5년 미만
- 사용 취소 시 만료된 포인트는 신규 적립 처리

### 6. 개인별 최대 보유 금액
- `member_point_config.point_max`로 회원별로 다른 제한 설정 가능
- 하드코딩 없이 동적으로 관리

### 7. Redis 기반 잔액 관리 (요약)
상세 캐시 전략과 키/TTL 정책은 `docs/redis.md`를 참조하세요.
여기서는 DB 관점에서 Redis가 “보조 캐시”임만 명시합니다.

---

## 테이블 설계

### 1. member_point_config (회원 포인트)
| 컬럼명 | 타입 | 제약조건 | 설명 |
|--------|------|----------|------|
| mem_no | BIGINT | PK | 회원번호 (회원 팀 member 테이블 참조) |
| point_max | BIGINT | NOT NULL | 개인별 보유 가능한 최대 금액 |
| created_at | TIMESTAMP | NOT NULL | 생성일시 |
| updated_at | TIMESTAMP | NOT NULL | 수정일시 |

**역할**:
- 개인별 최대 보유 금액 제한 관리
- 실제 잔액은 Redis Write-Through 방식으로 관리
- DB 계산 시 `SUM(point_instance.point_balance)` 사용
- 회원 팀의 member 테이블과 mem_no로 연동

---

### 2. point_instance (포인트 인스턴스)
| 컬럼명 | 타입 | 제약조건 | 설명 |
|--------|------|----------|------|
| point_no | BIGINT | PK, AUTO_INCREMENT | 포인트 인스턴스 번호 |
| mem_no | BIGINT | FK → member_point_config.mem_no, NOT NULL | 회원번호 |
| point_type | VARCHAR(20) | NOT NULL | 포인트 타입 (NORMAL, MANUAL) |
| point_init_balance | BIGINT | NOT NULL | 초기 지급 금액 |
| point_balance | BIGINT | NOT NULL | 현재 남은 금액 |
| order_id | VARCHAR(50) | | 주문번호 (주문으로 생성된 경우) |
| created_at | TIMESTAMP | NOT NULL | 생성일시 |
| expired_at | TIMESTAMP | NOT NULL | 만료일시 |

**포인트 타입**:
- `NORMAL`: 일반 적립 포인트
- `MANUAL`: 관리자 수기 지급 및 이벤트 포인트

**역할**:
- 적립된 포인트를 개별 엔티티로 관리
- 각 인스턴스의 초기 금액과 현재 잔액 추적
- 만료일 관리로 FIFO 정책 구현

**중요 규칙**:
- `point_balance`는 사용/취소에 따라 증감
- `point_init_balance`는 불변 (처음 적립된 금액)
- 만료된 포인트는 `expired_at < CURRENT_TIMESTAMP`로 판별

---

### 3. point_tx_history (포인트 거래 이력)
| 컬럼명 | 타입 | 제약조건 | 설명 |
|--------|------|----------|------|
| tx_no | BIGINT | PK, AUTO_INCREMENT | 거래 번호 |
| mem_no | BIGINT | FK → member_point_config.mem_no, NOT NULL | 회원번호 |
| point_no | BIGINT | FK → point_instance.point_no | 포인트 인스턴스 번호 |
| tx_type | VARCHAR(20) | NOT NULL | 거래 타입 (EARN, USE, USE_CANCEL, EARN_CANCEL) |
| tx_order | INT | | 거래순서 (같은 order_id 내에서 순서, 주로 USE 거래에서 사용) |
| amount | BIGINT | NOT NULL | 금액 (적립/취소: 양수, 사용: 음수) |
| order_id | VARCHAR(50) | | 주문번호 (사용/사용취소 시) |
| created_at | TIMESTAMP | NOT NULL | 생성일시 |

**거래 타입 (tx_type)**:
- `EARN`: 적립
- `USE`: 사용
- `USE_CANCEL`: 사용 취소
- `EARN_CANCEL`: 적립 취소

**역할**:
- 모든 포인트 변동 내역 기록 (감사 추적)
- `order_id`로 그룹핑하여 1원 단위 추적 가능
- 포인트 사용 내역 조회 및 취소 처리
- 이벤트 소싱 패턴의 이벤트 스트림 역할

**중요 규칙**:
- `amount`는 적립/취소 시 양수, 사용 시 음수
- `EARN` 거래는 `point_instance` 생성과 함께 기록
- `EARN_CANCEL`은 해당 인스턴스에 사용 이력이 1원이라도 있으면 수행 불가
- `USE` 거래는 여러 인스턴스에서 차감 가능 (같은 `order_id`)

---

### 4. point_config (포인트 설정)
| 컬럼명 | 타입 | 제약조건 | 설명 |
|--------|------|----------|------|
| config_key | VARCHAR(50) | PK | 설정 키 |
| config_value | VARCHAR(255) | NOT NULL | 설정 값 |
| description | VARCHAR(255) | | 설명 |
| created_at | TIMESTAMP | NOT NULL | 생성일시 |
| updated_at | TIMESTAMP | NOT NULL | 수정일시 |

**설정 종류**:
- `MAX_EARN_PER_TRANSACTION`: 1회 최대 적립 가능 포인트 (기본값: 100000)
- `MIN_EARN_PER_TRANSACTION`: 1회 최소 적립 가능 포인트 (기본값: 1)
- `DEFAULT_MAX_BALANCE`: 기본 최대 보유 가능 포인트 (기본값: 1000000)
- `MIN_EXPIRE_DAYS`: 최소 만료일 (일 단위, 기본값: 1)
- `MAX_EXPIRE_DAYS`: 최대 만료일 (일 단위, 기본값: 1825, 5년 미만)

**역할**:
- 하드코딩 없이 포인트 정책 동적 관리
- 운영 중 정책 변경 가능

---

## 인덱스 설계

```sql
-- point_instance
CREATE INDEX idx_point_instance_mem ON point_instance(mem_no);
CREATE INDEX idx_point_instance_order ON point_instance(order_id);
-- 포인트 사용 시 사용 가능한 인스턴스 조회 (MANUAL > NORMAL 순서는 enum 순서와 동일)
CREATE INDEX idx_point_instance_use ON point_instance(mem_no, point_type ASC, expired_at ASC, point_balance);
-- 만료된 포인트 조회
CREATE INDEX idx_point_instance_expired ON point_instance(expired_at, point_balance);

-- point_tx_history
CREATE INDEX idx_tx_history_mem ON point_tx_history(mem_no, created_at DESC);
CREATE INDEX idx_tx_history_point ON point_tx_history(point_no);
-- 사용 취소 시 주문별 사용 내역 조회 (커버링 인덱스)
CREATE INDEX idx_tx_history_order_cover ON point_tx_history(order_id, tx_type, tx_order DESC, point_no, amount);
CREATE INDEX idx_tx_history_type ON point_tx_history(tx_type, created_at DESC);
```

**인덱스 전략**:
- **커버링 인덱스**: `idx_event_history_order_cover`로 사용 취소 시 테이블 접근 불필요
- **복합 인덱스**: 조회 패턴에 맞춰 최적화 (`mem_no, point_type, expired_at`)
- **Auto Increment PK**: 순차 INSERT로 성능 유지

---

## 비즈니스 로직 설명

### 1. 적립 (EARN)

1. **포인트 타입 결정**: `NORMAL`, `MANUAL`, `EVENT` 중 선택
2. **정책 조회**: `point_config`에서 적립 제한 조회
   - `MAX_EARN_PER_TRANSACTION`, `MIN_EARN_PER_TRANSACTION`
   - `MIN_EXPIRE_DAYS`, `MAX_EXPIRE_DAYS`
3. **유효성 검증**:
   - 적립 금액이 최소~최대 범위 내인지 확인
   - 적립 후 총 잔액이 `member_point_config.point_max`를 초과하지 않는지 확인
   - 만료일이 최소 1일 이상, 최대 5년 미만인지 확인
4. **`point_instance` 생성**:
   - `point_init_balance`, `point_balance` 동일하게 설정
   - `expired_at` 설정 (적립일 + 지정 일수)
5. **`point_tx_history` 기록**:
   - `tx_type = EARN`, `amount = 적립금액`
6. **Redis Write-Through**: 회원 잔액 증가

---

### 2. 적립 취소 (EARN_CANCEL)

1. **원본 인스턴스 조회**: `point_no`로 조회
2. **검증**: 
   - `point_balance == point_init_balance` 확인 (전혀 사용되지 않았는지)
   - 일부라도 사용된 경우 취소 불가
3. **`point_instance.point_balance`를 0으로 설정**
4. **`point_tx_history` 기록**:
   - `tx_type = EARN_CANCEL`, `amount = 적립금액`
5. **Redis Write-Through**: 회원 잔액 감소

---

### 3. 사용 (USE)

1. **사용 가능한 포인트 인스턴스 조회** (수기 지급 우선, 만료일 짧은 순):
   ```sql
   SELECT * FROM point_instance
   WHERE mem_no = ? 
     AND point_balance > 0 
     AND expired_at >= CURRENT_TIMESTAMP
   ORDER BY point_type ASC, expired_at ASC;
   ```
   - `point_type ASC`: MANUAL > NORMAL 순서
   - `expired_at ASC`: 만료일이 짧은 순서

2. **여러 인스턴스에서 차례로 차감** (FIFO 방식):
   - 첫 번째 인스턴스에서 최대한 차감
   - 부족하면 다음 인스턴스에서 차감
   - 반복

3. **각 인스턴스의 `point_balance` 감소**

4. **`point_tx_history` 기록** (각 인스턴스마다):
   - `tx_type = USE`, `amount = -차감금액`, `order_id = 주문번호`, `tx_order = 순서`

5. **Redis Write-Through**: 회원 잔액 감소

**예시**:
- 사용 금액: 1200원
- 인스턴스 A: 1000원 (전부 사용)
- 인스턴스 B: 500원 중 200원 사용

`point_tx_history`:
```
tx_no: 1, point_no: A, tx_type: USE, amount: -1000, order_id: A1234, tx_order: 1
tx_no: 2, point_no: B, tx_type: USE, amount: -200, order_id: A1234, tx_order: 2
```

---

### 4. 사용 취소 (USE_CANCEL)

1. **원본 사용 거래 조회** (거래순서 역순으로):
   ```sql
   SELECT * FROM point_tx_history 
   WHERE order_id = ? AND tx_type = 'USE'
   ORDER BY tx_order DESC;
   ```

2. **각 인스턴스별로 처리**:
   - 인스턴스 조회: `point_instance` 테이블에서 `point_no`로 조회
   - 만료 여부 확인: `expired_at < CURRENT_TIMESTAMP`

3. **만료되지 않은 경우**:
   - 인스턴스의 `point_balance` 증가 (복원)
   - `point_tx_history` 기록: `tx_type = USE_CANCEL`, `amount = 취소금액`

4. **만료된 경우**:
   - **신규 인스턴스 생성**:
     - `point_type`: 원본과 동일
     - `point_init_balance`, `point_balance`: 취소 금액
     - `expired_at`: 현재 시간 + `MIN_EXPIRE_DAYS` (최소 만료일)
   - `point_tx_history` 기록: `tx_type = EARN`, `amount = 취소금액`

5. **Redis Write-Through**: 회원 잔액 증가

**예시**: C의 사용금액 1200원 중 1100원 부분 취소
- A (1000원): 만료됨 → 신규 인스턴스 E 생성 (1000원)
- B (200원): 만료 안됨 → `point_balance` 200 → 300 (100원만 복원)

---

## ERD 다이어그램

```
┌──────────────────────┐
│  member_point_config │
├──────────────────────┤
│ PK mem_no            │
│    point_max         │
│    created_at        │
│    updated_at        │
└──────────────────────┘
          │
          │ 1
          │
          │ N
          ▼
┌──────────────────────────┐          ┌──────────────────────┐
│   point_instance         │          │   point_config       │
├──────────────────────────┤          ├──────────────────────┤
│ PK point_no              │          │ PK config_key        │
│ FK mem_no                │          │    config_value      │
│    point_type            │          │    description       │
│    point_init_balance    │          │    created_at        │
│    point_balance         │          │    updated_at        │
│    order_id              │          └──────────────────────┘
│    created_at            │
│    expired_at            │
├──────────────────────────┤
│ IDX: mem_no             │
│ IDX: order_id           │
│ IDX: (mem_no, point_type DESC,│
│       expired_at ASC, point_balance)
│ IDX: (expired_at, point_balance)
└──────────────────────────┘
          │
          │ 1
          │
          │ N
          ▼
┌──────────────────────────┐
│  point_tx_history        │
├──────────────────────────┤
│ PK tx_no                 │
│ FK mem_no                │
│ FK point_no              │
│    tx_type               │
│    tx_order              │
│    amount                │
│    order_id              │
│    created_at            │
├──────────────────────────┤
│ IDX: (mem_no, created_at DESC)
│ IDX: point_no
│ IDX: (order_id, tx_type, tx_order DESC, point_no, amount)
│ IDX: (tx_type, created_at DESC)
└──────────────────────────┘
```

---

## 예시 시나리오 데이터

### 1. 1000원 적립 (인스턴스 A)
```
point_instance:
  point_no: 1, mem_no: 1, point_type: NORMAL
  point_init_balance: 1000, point_balance: 1000
  expired_at: 2026-01-01 (오늘 + 365일, 1년 후 만료)

point_tx_history:
  tx_no: 1, mem_no: 1, point_no: 1
  tx_type: EARN, amount: 1000

Redis 잔액:
  0 → 1000
```

---

### 2. 500원 적립 (인스턴스 B)
```
point_instance:
  point_no: 2, mem_no: 1, point_type: NORMAL
  point_init_balance: 500, point_balance: 500
  expired_at: 2026-06-01 (오늘 + 180일, 6개월 후 만료)

point_tx_history:
  tx_no: 2, mem_no: 1, point_no: 2
  tx_type: EARN, amount: 500

Redis 잔액:
  1000 → 1500
```

---

### 3. 주문번호 A1234에서 1200원 사용
```
point_instance 업데이트:
  point_no: 1 → point_balance: 1000 → 0
  point_no: 2 → point_balance: 500 → 300

point_tx_history:
  tx_no: 3, mem_no: 1, point_no: 1
  tx_type: USE, amount: -1000, order_id: A1234
  
  tx_no: 4, mem_no: 1, point_no: 2
  tx_type: USE, amount: -200, order_id: A1234

Redis 잔액:
  1500 → 300
```

---

### 4. A의 적립이 만료됨
```
point_instance:
  point_no: 1 → expired_at < CURRENT_TIMESTAMP (만료)
```

---

### 5. C의 사용금액 1200원 중 1100원 부분 사용취소
```
1. A1234 주문의 사용 거래 조회 (tx_order 역순):
   tx_no: 4 (point_no: 2, amount: -200, tx_order: 2) ← 나중에 사용된 것부터 취소
   tx_no: 3 (point_no: 1, amount: -1000, tx_order: 1)

2. 1100원 취소 처리:
   - A (1000원): 만료됨 → 신규 인스턴스 생성
   - B (100원): 만료 안됨 → point_balance 복원

point_instance 생성/업데이트:
  point_no: 3 (신규), mem_no: 1, point_type: NORMAL
  point_init_balance: 1000, point_balance: 1000
  expired_at: 2025-10-02 (오늘 + 1일, 최소 만료일)
  
  point_no: 2 → point_balance: 300 → 400

point_tx_history:
  tx_no: 5, mem_no: 1, point_no: 3
  tx_type: EARN, amount: 1000
  (A가 만료되어 신규 적립)
  
  tx_no: 6, mem_no: 1, point_no: 2
  tx_type: USE_CANCEL, amount: 100, order_id: A1234

Redis 잔액:
  300 → 1400
```

---

## 주요 쿼리 예시

### 1. 사용 가능한 포인트 조회
```sql
SELECT * FROM point_instance
WHERE mem_no = 1
  AND point_balance > 0
  AND expired_at >= CURRENT_TIMESTAMP
ORDER BY point_type DESC, expired_at ASC;
```

### 2. 주문별 사용 내역 조회 (사용 취소 시)
```sql
SELECT point_no, amount, tx_order
FROM point_tx_history
WHERE order_id = 'A1234' AND tx_type = 'USE'
ORDER BY tx_order DESC;
```

### 3. 회원 포인트 이력 조회
```sql
SELECT * FROM point_tx_history
WHERE mem_no = 1
ORDER BY created_at DESC
LIMIT 100;
```

### 4. 만료 예정 포인트 조회
```sql
SELECT * FROM point_instance
WHERE expired_at BETWEEN CURRENT_TIMESTAMP AND DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 30 DAY)
  AND point_balance > 0
ORDER BY expired_at ASC;
```

---

## 성능 최적화 전략

### 1. 인덱스 최적화
- **커버링 인덱스**: 사용 취소 시 테이블 접근 불필요
- **복합 인덱스**: 조회 패턴에 맞춘 최적화
- **Auto Increment PK**: 순차 INSERT로 성능 유지

### 2. 대용량 데이터 대응
- **파티셔닝**: `point_tx_history`를 월별로 파티셔닝
- **아카이빙**: 6개월 이상 된 거래는 별도 테이블로 이동
- **통계 테이블**: 집계 성능 향상을 위한 요약 테이블

### 3. 동시성 제어
- **낙관적 락**: `point_instance.point_balance` 업데이트 시
- **트랜잭션**: 포인트 사용/취소는 원자적으로 처리
- **데드락 방지**: 인스턴스 번호 순서로 락 획득

---

## 제약 조건 및 검증

### 1. 비즈니스 규칙
- 포인트 잔액은 항상 0 이상
- 적립 금액은 1원 이상, 10만원 이하
- 만료일은 적립일로부터 1일 이상, 5년 미만
- 일부 사용된 포인트는 적립 취소 불가

### 2. 데이터 무결성
- `SUM(point_instance.point_balance) = SUM(point_tx_history.amount WHERE tx_type IN ('EARN', 'EARN_CANCEL', 'USE', 'USE_CANCEL', 'EXCEED_LIMIT'))` (거래 이력과 일치)
- **Redis 잔액 = SUM(point_instance.point_balance)** (Write-Through 캐싱)
- `point_instance.point_balance <= point_instance.point_init_balance` (항상 작거나 같음)
- 만료된 포인트는 사용 불가 (`expired_at >= CURRENT_TIMESTAMP`)

### 3. 동시성 제어
- 포인트 사용 시 `point_balance` 업데이트는 트랜잭션 내에서 처리
- 낙관적 락으로 동시 수정 방지

---

## 확장 가능성

### 1. 포인트 타입 추가
- `point_type`에 새로운 타입 추가 가능 (예: REWARD, REFERRAL)
- `point_config`에서 타입별 정책 관리

### 2. 포인트 전환
- 포인트를 다른 회원에게 전환 기능 추가 가능
- `point_tx_history`에 `TRANSFER` 거래 타입 추가

### 3. 포인트 등급제
- `point_balance`에 `point_grade` 컬럼 추가
- 등급별로 다른 `point_max`, 적립률 적용

### 4. 포인트 소멸 알림
- `point_instance.expired_at`을 기준으로 만료 예정 포인트 알림
- 배치 작업으로 만료 7일 전 알림 발송

### 5. 파티셔닝 전략
- **point_tx_history**: 월별 파티셔닝 (created_at 기준)
- **point_instance**: 월별 파티셔닝 (expired_at 기준)
- **성능 최적화**: 대용량 데이터 처리 시 쿼리 성능 향상
- **관리 효율성**: 오래된 데이터 아카이빙 및 삭제 용이

