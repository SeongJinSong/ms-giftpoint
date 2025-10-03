package com.ms.giftpoint;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * MS 페이먼츠 무료 포인트 시스템 메인 애플리케이션
 * 
 * @author musinsa
 * @version 1.0.0
 */
@SpringBootApplication
@EnableAspectJAutoProxy
public class GiftPointApplication {

    public static void main(String[] args) {
        SpringApplication.run(GiftPointApplication.class, args);
    }
}

