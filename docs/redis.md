# Redis 캐싱 전략 (핵심 요약)

## 목적
- 포인트 잔액 조회/사용 성능 최적화
- Redis는 캐시, DB는 진실의 원천

## 캐시 키 설계
- 잔액: `point:balance:{mem_no}` (String, TTL 24h)

## 핵심 플로우
- 조회: Cache-Aside
  1) GET `point:balance:{mem_no}`
  2) Miss 시 DB에서 읽고 SETEX(24h)
- 사용(차감): Lua 스크립트로 원자적 차감 → DB 비동기 반영
- 취소: DB 먼저 처리 성공 시 캐시 삭제(Invalidate)
 - 만료 경합: DB 최종 검증에서 만료/잔액부족이면 거래 실패 처리 + Redis 보정(INCRBY)

## Lua 스크립트 (원자적 차감)
```lua
-- KEYS[1] = point:balance:{mem_no}
-- ARGV[1] = amount
local key = KEYS[1]
local amount = tonumber(ARGV[1])
local balance = redis.call('GET', key)
if not balance then return 0 end
balance = tonumber(balance)
if balance < amount then return 0 end
redis.call('DECRBY', key, amount)
return 1
```

예시 호출 (Python 유사)
```python
lua = """
local key = KEYS[1]
local amount = tonumber(ARGV[1])
local balance = redis.call('GET', key)
if not balance then return 0 end
balance = tonumber(balance)
if balance < amount then return 0 end
redis.call('DECRBY', key, amount)
return 1
"""
result = redis.eval(lua, 1, f'point:balance:{mem_no}', amount)
if result != 1:
    raise InsufficientPointError
```

## 최소 처리 규칙
- 사용 성공 후 DB 업데이트 실패 시:
  - Redis INCRBY로 보정 후 재시도 큐로 전달
- 취소 성공 후:
  - DEL `point:balance:{mem_no}` (다음 조회 시 DB로 재구축)
- 적립 성공 후:
  - 캐시 존재 시 INCRBY, 없으면 무시(다음 조회 시 채움)
 - 만료 Δ분 전 선제 Invalidate(선택): 레이스 확률 완화, 미스 증가 감수

## 모니터링(필수 메트릭만)
- Cache Hit Rate(>95%), Lua 실패율(= 부족/미스 대비), 재시도 큐 적체, Redis 응답시간

## 요약
- 조회: Cache-Aside
- 사용: Lua 원자 차감 → DB 반영, 실패 시 보정
- 취소: DB 우선 → 캐시 Invalidate
- 간단·안전·고성능 구성

