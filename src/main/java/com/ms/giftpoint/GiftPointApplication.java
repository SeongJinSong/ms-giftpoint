package com.ms.giftpoint;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * MS 페이먼츠 무료 포인트 시스템 메인 애플리케이션
 * 
 * @author musinsa
 * @version 1.0.0
 */
@SpringBootApplication
@EnableAspectJAutoProxy
@EnableScheduling // 스케줄링 활성화
public class GiftPointApplication {

    public static void main(String[] args) {
        SpringApplication.run(GiftPointApplication.class, args);
    }
}

