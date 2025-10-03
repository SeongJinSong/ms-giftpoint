package com.ms.giftpoint.global.config;

import org.h2.tools.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.sql.SQLException;

/**
 * H2 TCP 서버 설정
 * - 개발 환경에서 외부 도구로 DB 접속 가능
 * - Spring 앱과 함께 시작/종료됨
 */
@Profile("dev")
@Configuration
public class H2TcpServerConfig {

    @Bean(initMethod = "start", destroyMethod = "stop")
    public Server h2TcpServer() throws SQLException {
        return Server.createTcpServer(
                "-tcp",
                "-tcpAllowOthers",
                "-tcpPort", "9093",
                "-ifNotExists"
        );
    }
}
