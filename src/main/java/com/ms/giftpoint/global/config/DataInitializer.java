package com.ms.giftpoint.global.config;

import com.ms.giftpoint.domain.point.entity.MemberPointConfig;
import com.ms.giftpoint.domain.point.entity.PointConfig;
import com.ms.giftpoint.domain.point.enums.ConfigKey;
import com.ms.giftpoint.domain.point.repository.MemberPointRepository;
import com.ms.giftpoint.domain.point.repository.PointConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * 초기 데이터 세팅
 * - point_config 테이블에 기본 설정값 입력
 * - 테스트용 회원 포인트 잔액 초기화
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final PointConfigRepository pointConfigRepository;
    private final MemberPointRepository memberPointRepository;

    @Override
    public void run(String... args) {
        log.info("초기 데이터 세팅 시작");

        // point_config 초기화
        initializePointConfig();
        
        // point_balance 초기화 (테스트용 회원)
        initializePointBalance();

        log.info("초기 데이터 세팅 완료");
    }

    /**
     * point_config 초기 데이터 입력
     */
    private void initializePointConfig() {
        if (pointConfigRepository.count() > 0) {
            log.info("이미 설정 데이터가 존재합니다. point_config 초기화를 스킵합니다.");
            return;
        }

        Arrays.asList(
            createConfig(ConfigKey.MIN_EARN_PER_TX, "1", "1회 최소 적립 포인트"),
            createConfig(ConfigKey.MAX_EARN_PER_TX, "100000", "1회 최대 적립 포인트"),
            createConfig(ConfigKey.MIN_EXPIRE_DAYS, "1", "최소 만료일 (일)"),
            createConfig(ConfigKey.MAX_EXPIRE_DAYS, "1825", "최대 만료일 (일, 5년 미만)")
        ).forEach(pointConfigRepository::save);

        log.info("point_config 초기화 완료: {} 건", pointConfigRepository.count());
    }

    /**
     * member_point_config 초기 데이터 입력 (테스트용 회원 1~5번)
     * - pointBalance 제거됨: 실제 잔액은 point_instance에서 실시간 계산
     */
    private void initializePointBalance() {
        if (memberPointRepository.count() > 0) {
            log.info("이미 회원 데이터가 존재합니다. member_point_config 초기화를 스킵합니다.");
            return;
        }

        // 테스트용 회원 5명 생성 (회원번호 1~5)
        for (long memberNumber = 1; memberNumber <= 5; memberNumber++) {
            MemberPointConfig memberPointConfig = MemberPointConfig.builder()
                    .memberNumber(memberNumber)
                    .maxPointBalance(1000000L) // 기본 최대 보유 포인트
                    .build();
            memberPointRepository.save(memberPointConfig);
        }

        log.info("member_point_config 초기화 완료: {} 건", memberPointRepository.count());
    }

    private PointConfig createConfig(ConfigKey key, String value, String description) {
        return PointConfig.builder()
                .configKey(key)
                .configValue(value)
                .description(description)
                .build();
    }
}

