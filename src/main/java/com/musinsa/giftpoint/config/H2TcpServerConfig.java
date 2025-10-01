package com.musinsa.giftpoint.config;

import org.h2.tools.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.sql.SQLException;

/**
 * H2 TCP 서버 설정 클래스
 * H2 데이터베이스를 TCP 모드로 실행하여 외부 도구에서 접속 가능하게 함
 */
@Configuration
public class H2TcpServerConfig {

    /**
     * H2 TCP 서버를 시작하는 Bean
     * 포트 9092에서 TCP 서버를 실행하여 외부 도구에서 접속 가능하게 함
     * 
     * @return H2 TCP 서버 인스턴스
     * @throws SQLException SQL 예외 발생 시
     */
    @Bean(initMethod = "start", destroyMethod = "stop")
    public Server h2TcpServer() throws SQLException {
        return Server.createTcpServer(
            "-tcp",           // TCP 모드로 실행
            "-tcpAllowOthers", // 다른 호스트에서 접속 허용
            "-tcpPort", "9092", // TCP 포트 설정
            "-ifNotExists"   // 데이터베이스가 없으면 자동 생성
        );
    }
}
