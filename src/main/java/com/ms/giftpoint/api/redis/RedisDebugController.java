package com.ms.giftpoint.api.redis;

import com.ms.giftpoint.domain.point.service.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis 조회 전용 컨트롤러 (디버그/운영 점검 용도)
 */
@Slf4j
@RestController
@RequestMapping("/api/redis")
@RequiredArgsConstructor
public class RedisDebugController {

    private final RedisService redisService;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 회원 잔액(Write-Through 캐시) 조회 - Redis 원본 값 반환
     */
    @GetMapping("/members/{memberNumber}/balance")
    public ResponseEntity<Long> getMemberBalance(@PathVariable Long memberNumber) {
        Long balance = redisService.getMemberBalance(memberNumber);
        if (balance == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(balance);
    }

    /**
     * 키 패턴으로 Redis 키 조회 (예: pattern=member:balance:*)
     */
    @GetMapping("/keys")
    public ResponseEntity<List<String>> getKeys(@RequestParam String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        return ResponseEntity.ok(keys == null ? List.of() : keys.stream().sorted().toList());
    }

    /**
     * 임의 키 값 조회
     */
    @GetMapping("/get")
    public ResponseEntity<String> getValue(@RequestParam String key) {
        Object val = redisTemplate.opsForValue().get(key);
        return val == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(String.valueOf(val));
    }

    /**
     * 키 TTL 조회 (초)
     */
    @GetMapping("/ttl")
    public ResponseEntity<Long> getTtl(@RequestParam String key) {
        Long ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        if (ttl == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ttl);
    }

    /**
     * 회원 잔액 키 TTL 갱신 (현재 값을 TTL 포함으로 재저장)
     */
    @PostMapping("/members/{memberNumber}/balance/refresh-ttl")
    public ResponseEntity<String> refreshMemberBalanceTtl(@PathVariable Long memberNumber) {
        Object val = redisTemplate.opsForValue().get("member:balance:" + memberNumber);
        if (val == null) {
            return ResponseEntity.notFound().build();
        }
        try {
            long balance = Long.parseLong(String.valueOf(val));
            redisService.setMemberBalance(memberNumber, balance);
            Long ttl = redisTemplate.getExpire("member:balance:" + memberNumber, TimeUnit.SECONDS);
            return ResponseEntity.ok("refreshed, ttl=" + ttl);
        } catch (NumberFormatException e) {
            return ResponseEntity.internalServerError().body("value is not a number: " + val);
        }
    }
}


