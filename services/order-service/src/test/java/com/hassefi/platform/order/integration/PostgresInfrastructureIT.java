package com.hassefi.platform.order.integration;

import com.hassefi.platform.order.domain.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class PostgresInfrastructureIT
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private PostgreSQLContainer postgres;

    @Test
    void shouldStartPostgresContainer() {

        assertTrue(postgres.isRunning());
    }

    @Test
    void shouldConnectToIsolatedTestDatabase()
            throws SQLException {

        try (var connection = dataSource.getConnection()) {

            assertTrue(connection.isValid(5));

            assertEquals(
                    "PostgreSQL",
                    connection.getMetaData()
                            .getDatabaseProductName()
            );

            assertEquals(
                    18,
                    connection.getMetaData()
                            .getDatabaseMajorVersion()
            );
        }

        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "order_test_db",
                databaseName
        );
    }

    @Test
    void shouldApplyAllLiquibaseMigrations() {

        Long migrationCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM databasechangelog
                        WHERE author = 'platform'
                          AND exectype = 'EXECUTED'
                          AND id IN (
                              'order-001',
                              'order-002',
                              'order-003',
                              'order-004'
                          )
                        """,
                Long.class
        );

        assertEquals(4L, migrationCount);
    }

    @Test
    void shouldCreateOrderTables() {

        Boolean ordersExists = jdbcTemplate.queryForObject(
                """
                        SELECT to_regclass('public.orders')
                               IS NOT NULL
                        """,
                Boolean.class
        );

        Boolean orderItemsExists = jdbcTemplate.queryForObject(
                """
                        SELECT to_regclass('public.order_items')
                               IS NOT NULL
                        """,
                Boolean.class
        );

        assertEquals(Boolean.TRUE, ordersExists);
        assertEquals(Boolean.TRUE, orderItemsExists);
    }

    @Test
    void shouldInitializeOrderRepository() {

        assertNotNull(orderRepository);
    }
}