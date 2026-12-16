package com.hassefi.platform.order.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestConfiguration {

    @Bean
    @ServiceConnection
    public PostgreSQLContainer postgresContainer() {

        return new PostgreSQLContainer("postgres:18")
                .withDatabaseName("order_test_db")
                .withUsername("order_test_user")
                .withPassword("order_test_password");
    }
}