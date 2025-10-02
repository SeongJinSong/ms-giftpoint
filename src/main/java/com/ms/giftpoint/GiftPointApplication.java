package com.ms.giftpoint;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * MS 페이먼츠 무료 포인트 시스템 메인 애플리케이션
 * 
 * @author musinsa
 * @version 1.0.0
 */
@SpringBootApplication
@EnableCaching
public class GiftPointApplication {

    public static void main(String[] args) {
        SpringApplication.run(GiftPointApplication.class, args);
    }
}

