package com.ms.giftpoint.domain.point.controller;

import com.ms.giftpoint.domain.point.dto.ConfigResponse;
import com.ms.giftpoint.domain.point.dto.ConfigUpdateRequest;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.service.PointConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 포인트 설정 관리 컨트롤러
 * - 설정 조회/변경 API
 * - Redis 캐시 무효화
 */
@Slf4j
@RestController
@RequestMapping("/api/points/config")
@RequiredArgsConstructor
public class PointConfigController {

    private final PointConfigService pointConfigService;

    /**
     * 모든 설정 조회
     */
    @GetMapping
    public ResponseEntity<List<ConfigResponse>> getAllConfigs() {
        log.info("모든 포인트 설정 조회 API 호출");
        
        List<ConfigResponse> configs = pointConfigService.getAllConfigs()
                .stream()
                .map(ConfigResponse::from)
                .toList();
        
        return ResponseEntity.ok(configs);
    }

    /**
     * 설정을 Map 형태로 조회
     */
    @GetMapping("/map")
    public ResponseEntity<Map<ConfigKey, String>> getAllConfigsAsMap() {
        log.info("포인트 설정 Map 조회 API 호출");
        
        Map<ConfigKey, String> configMap = pointConfigService.getAllConfigsAsMap();
        
        return ResponseEntity.ok(configMap);
    }

    /**
     * 특정 설정 조회
     */
    @GetMapping("/{configKey}")
    public ResponseEntity<ConfigResponse> getConfig(@PathVariable ConfigKey configKey) {
        log.info("포인트 설정 조회 API 호출: {}", configKey);
        
        String configValue = pointConfigService.getConfigValue(configKey);
        
        ConfigResponse response = ConfigResponse.builder()
                .configKey(configKey.name())
                .configValue(configValue)
                .build();
        
        return ResponseEntity.ok(response);
    }

    /**
     * 설정 변경
     */
    @PutMapping("/{configKey}")
    public ResponseEntity<ConfigResponse> updateConfig(
            @PathVariable ConfigKey configKey,
            @Valid @RequestBody ConfigUpdateRequest request) {
        log.info("포인트 설정 변경 API 호출: {} = {}", configKey, request.getConfigValue());
        
        var updatedConfig = pointConfigService.updateConfig(configKey, request.getConfigValue());
        
        ConfigResponse response = ConfigResponse.from(updatedConfig);
        
        return ResponseEntity.ok(response);
    }

    /**
     * 모든 설정 캐시 무효화
     */
    @PostMapping("/cache/evict")
    public ResponseEntity<String> evictAllConfigCache() {
        log.info("포인트 설정 캐시 무효화 API 호출");
        
        pointConfigService.evictAllConfigCache();
        
        return ResponseEntity.ok("모든 설정 캐시가 무효화되었습니다");
    }
}
