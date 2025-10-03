package com.ms.giftpoint.global.config;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

/**
 * dev 환경에서 H2 TCP 서버가 먼저 떠야 DataSource가 연결에 성공할 수 있음
 */
@Profile("dev")
@Configuration
public class DevDataSourceConfig {

    @Primary
    @Bean
    @DependsOn("h2TcpServer")
    public DataSource dataSource(DataSourceProperties properties) {
        // application.yml 설정을 그대로 사용하여 DataSource 생성
        return properties.initializeDataSourceBuilder().build();
    }
}


