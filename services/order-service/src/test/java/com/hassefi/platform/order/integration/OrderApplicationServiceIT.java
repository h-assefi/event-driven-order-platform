package com.hassefi.platform.order.integration;

import com.hassefi.platform.order.application.service.OrderApplicationService;
import com.hassefi.platform.order.domain.exception.InvalidOrderStateException;
import com.hassefi.platform.order.domain.exception.OrderNotFoundException;
import com.hassefi.platform.order.domain.exception.PaymentMismatchException;
import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.domain.repository.VersionedOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

class OrderApplicationServiceIT
        extends AbstractPostgresIntegrationTest {

    private static final Instant CREATION_TIME =
            Instant.parse("2026-01-01T10:00:00.123456789Z");

    private static final Instant PAYMENT_TIME =
            Instant.parse("2026-01-01T10:00:30.987654321Z");

    private static final Instant EXPECTED_CREATION_TIME =
            CREATION_TIME.truncatedTo(ChronoUnit.MICROS);

    private static final Instant EXPECTED_PAYMENT_TIME =
            PAYMENT_TIME.truncatedTo(ChronoUnit.MICROS);

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Currency USD =
            Currency.getInstance("USD");

    private static final UUID CUSTOMER_ID =
            UUID.fromString(
                    "10000000-0000-0000-0000-000000000001"
            );

    private static final UUID KEYBOARD_ID =
            UUID.fromString(
                    "20000000-0000-0000-0000-000000000001"
            );

    private static final UUID MOUSE_ID =
            UUID.fromString(
                    "20000000-0000-0000-0000-000000000002"
            );

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    private static final Money EXPECTED_TOTAL =
            new Money(12997L, EUR);

    @Autowired
    private OrderApplicationService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private Clock clock;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {

        jdbcTemplate.update("DELETE FROM orders");

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        when(clock.instant()).thenReturn(CREATION_TIME);
    }

    // IT01
    @Test
    void shouldPlaceOrderAndCommitOrderItems() {

        VersionedOrder result = placeOrder();

        Order order = result.order();

        assertThat(order.getId()).isNotNull();

        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        assertThat(order.getTotalAmount())
                .isEqualTo(EXPECTED_TOTAL);

        assertThat(result.version()).isZero();

        assertThat(countOrders()).isEqualTo(1L);
        assertThat(countOrderItems()).isEqualTo(2L);

        assertThat(readDatabaseStatus(order.getId()))
                .isEqualTo("PENDING_PAYMENT");

        assertThat(readDatabaseVersion(order.getId()))
                .isZero();
    }

    // IT02
    @Test
    void shouldRetrieveCompletePersistedOrder() {

        VersionedOrder created = placeOrder();

        VersionedOrder retrieved =
                service.getOrder(created.order().getId());

        Order order = retrieved.order();

        assertThat(order)
                .isNotSameAs(created.order());

        assertThat(order.getId())
                .isEqualTo(created.order().getId());

        assertThat(order.getCustomerId())
                .isEqualTo(CUSTOMER_ID);

        assertThat(order.getCustomerEmail())
                .isEqualTo(CUSTOMER_EMAIL);

        assertThat(order.getItems())
                .containsExactlyElementsOf(createItems());

        assertThat(order.getTotalAmount())
                .isEqualTo(EXPECTED_TOTAL);

        assertThat(order.getCreatedAt())
                .isEqualTo(EXPECTED_CREATION_TIME);

        assertThat(order.getUpdatedAt())
                .isEqualTo(EXPECTED_CREATION_TIME);

        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        assertThat(retrieved.version()).isZero();
    }

    // IT03
    @Test
    void shouldRejectRetrievingMissingOrder() {

        UUID missingOrderId = UUID.randomUUID();

        assertThatThrownBy(() ->
                service.getOrder(missingOrderId)
        ).isInstanceOf(OrderNotFoundException.class);

        assertThat(countOrders()).isZero();
        assertThat(countOrderItems()).isZero();
    }

    // IT04
    @Test
    void shouldAuthorizePaymentAndPersistPaidStatus() {

        VersionedOrder created = placeOrder();
        UUID orderId = created.order().getId();

        advanceClockToPaymentTime();

        VersionedOrder authorized =
                service.authorizePayment(
                        orderId,
                        EXPECTED_TOTAL
                );

        assertThat(authorized.order().getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(authorized.version())
                .isEqualTo(1L);

        VersionedOrder reloaded = service.getOrder(orderId);

        assertThat(reloaded.order().getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(reloaded.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(reloaded.version())
                .isEqualTo(1L);

        assertThat(readDatabaseStatus(orderId))
                .isEqualTo("PAID");

        assertThat(readDatabaseVersion(orderId))
                .isEqualTo(1L);

        assertImmutableAttributesUnchanged(
                created.order(),
                reloaded.order()
        );

        assertThat(countOrderItems()).isEqualTo(2L);
    }

    // IT05
    @Test
    void shouldDeclinePaymentAndPersistFailedStatus() {

        VersionedOrder created = placeOrder();
        UUID orderId = created.order().getId();

        advanceClockToPaymentTime();

        VersionedOrder declined =
                service.declinePayment(
                        orderId,
                        EXPECTED_TOTAL
                );

        assertThat(declined.order().getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        assertThat(declined.version())
                .isEqualTo(1L);

        VersionedOrder reloaded = service.getOrder(orderId);

        assertThat(reloaded.order().getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        assertThat(reloaded.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(reloaded.version())
                .isEqualTo(1L);

        assertThat(readDatabaseStatus(orderId))
                .isEqualTo("PAYMENT_FAILED");

        assertThat(readDatabaseVersion(orderId))
                .isEqualTo(1L);

        assertImmutableAttributesUnchanged(
                created.order(),
                reloaded.order()
        );
    }

    // IT06
    @Test
    void shouldHandleDuplicateAuthorizationIdempotently() {

        UUID orderId = placeOrder().order().getId();

        advanceClockToPaymentTime();

        service.authorizePayment(orderId, EXPECTED_TOTAL);

        when(clock.instant())
                .thenReturn(PAYMENT_TIME.plusSeconds(60));

        VersionedOrder duplicate =
                service.authorizePayment(
                        orderId,
                        EXPECTED_TOTAL
                );

        assertThat(duplicate.order().getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(duplicate.version())
                .isEqualTo(1L);

        VersionedOrder reloaded = service.getOrder(orderId);

        assertThat(reloaded.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(reloaded.version())
                .isEqualTo(1L);

        assertThat(readDatabaseVersion(orderId))
                .isEqualTo(1L);

        assertThat(countOrders()).isEqualTo(1L);
        assertThat(countOrderItems()).isEqualTo(2L);
    }

    // IT07
    @Test
    void shouldHandleDuplicateDeclineIdempotently() {

        UUID orderId = placeOrder().order().getId();

        advanceClockToPaymentTime();

        service.declinePayment(orderId, EXPECTED_TOTAL);

        when(clock.instant())
                .thenReturn(PAYMENT_TIME.plusSeconds(60));

        VersionedOrder duplicate =
                service.declinePayment(
                        orderId,
                        EXPECTED_TOTAL
                );

        assertThat(duplicate.order().getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        assertThat(duplicate.version())
                .isEqualTo(1L);

        VersionedOrder reloaded = service.getOrder(orderId);

        assertThat(reloaded.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(reloaded.version())
                .isEqualTo(1L);

        assertThat(readDatabaseVersion(orderId))
                .isEqualTo(1L);
    }

    // IT08
    @Test
    void shouldRejectIncorrectPaymentAmountWithoutDatabaseChanges() {

        UUID orderId = placeOrder().order().getId();

        advanceClockToPaymentTime();

        Money incorrectAmount = new Money(100L, EUR);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        orderId,
                        incorrectAmount
                )
        ).isInstanceOf(PaymentMismatchException.class);

        assertThatThrownBy(() ->
                service.declinePayment(
                        orderId,
                        incorrectAmount
                )
        ).isInstanceOf(PaymentMismatchException.class);

        assertOrderRemainsPending(orderId);
    }

    // IT09
    @Test
    void shouldRejectIncorrectPaymentCurrencyWithoutDatabaseChanges() {

        UUID orderId = placeOrder().order().getId();

        advanceClockToPaymentTime();

        Money incorrectCurrency =
                new Money(EXPECTED_TOTAL.amount(), USD);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        orderId,
                        incorrectCurrency
                )
        ).isInstanceOf(PaymentMismatchException.class);

        assertThatThrownBy(() ->
                service.declinePayment(
                        orderId,
                        incorrectCurrency
                )
        ).isInstanceOf(PaymentMismatchException.class);

        assertOrderRemainsPending(orderId);
    }

    // IT10
    @Test
    void shouldPreserveTerminalStatesAfterConflictingPaymentOutcomes() {

        UUID paidOrderId = placeOrder().order().getId();

        UUID failedOrderId = placeOrder().order().getId();

        advanceClockToPaymentTime();

        service.authorizePayment(
                paidOrderId,
                EXPECTED_TOTAL
        );

        service.declinePayment(
                failedOrderId,
                EXPECTED_TOTAL
        );

        when(clock.instant())
                .thenReturn(PAYMENT_TIME.plusSeconds(60));

        assertThatThrownBy(() ->
                service.declinePayment(
                        paidOrderId,
                        EXPECTED_TOTAL
                )
        ).isInstanceOf(InvalidOrderStateException.class);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        failedOrderId,
                        EXPECTED_TOTAL
                )
        ).isInstanceOf(InvalidOrderStateException.class);

        VersionedOrder paid =
                service.getOrder(paidOrderId);

        VersionedOrder failed =
                service.getOrder(failedOrderId);

        assertThat(paid.order().getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(failed.order().getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        assertThat(paid.version()).isEqualTo(1L);
        assertThat(failed.version()).isEqualTo(1L);

        assertThat(paid.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(failed.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(countOrders()).isEqualTo(2L);
        assertThat(countOrderItems()).isEqualTo(4L);
    }

    // IT11
    @Test
    void shouldPreserveTimestampPrecisionAcrossDatabaseRoundTrips() {

        VersionedOrder created = placeOrder();
        UUID orderId = created.order().getId();

        VersionedOrder reloaded =
                service.getOrder(orderId);

        assertThat(created.order().getCreatedAt())
                .isEqualTo(EXPECTED_CREATION_TIME);

        assertThat(reloaded.order().getCreatedAt())
                .isEqualTo(created.order().getCreatedAt());

        assertThat(reloaded.order().getUpdatedAt())
                .isEqualTo(created.order().getUpdatedAt());

        advanceClockToPaymentTime();

        VersionedOrder authorized =
                service.authorizePayment(
                        orderId,
                        EXPECTED_TOTAL
                );

        VersionedOrder finalState =
                service.getOrder(orderId);

        assertThat(authorized.order().getUpdatedAt())
                .isEqualTo(EXPECTED_PAYMENT_TIME);

        assertThat(finalState.order().getUpdatedAt())
                .isEqualTo(authorized.order().getUpdatedAt());

        assertThat(finalState.order().getCreatedAt())
                .isEqualTo(EXPECTED_CREATION_TIME);

        assertThat(finalState.version())
                .isEqualTo(1L);
    }

    // IT12
    @Test
    void shouldRollbackOrderCreationAndPaymentUpdateTogether() {

        UUID existingOrderId =
                placeOrder().order().getId();

        advanceClockToPaymentTime();

        UUID rolledBackOrderId =
                transactionTemplate.execute(status -> {

                    VersionedOrder newOrder = placeOrder();

                    VersionedOrder authorized =
                            service.authorizePayment(
                                    existingOrderId,
                                    EXPECTED_TOTAL
                            );

                    assertThat(authorized.version())
                            .isEqualTo(1L);

                    assertThat(countOrders())
                            .isEqualTo(2L);

                    assertThat(countOrderItems())
                            .isEqualTo(4L);

                    assertThat(readDatabaseStatus(existingOrderId))
                            .isEqualTo("PAID");

                    status.setRollbackOnly();

                    return newOrder.order().getId();
                });

        assertThat(rolledBackOrderId).isNotNull();

        assertThatThrownBy(() ->
                service.getOrder(rolledBackOrderId)
        ).isInstanceOf(OrderNotFoundException.class);

        assertOrderRemainsPending(existingOrderId);

        assertThat(countOrders()).isEqualTo(1L);
        assertThat(countOrderItems()).isEqualTo(2L);
    }

    private VersionedOrder placeOrder() {

        return service.placeOrder(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                EUR,
                createItems()
        );
    }

    private List<OrderItem> createItems() {

        return List.of(
                new OrderItem(
                        KEYBOARD_ID,
                        "Mechanical Keyboard",
                        2,
                        new Money(4999L, EUR)
                ),
                new OrderItem(
                        MOUSE_ID,
                        "Wireless Mouse",
                        1,
                        new Money(2999L, EUR)
                )
        );
    }

    private void advanceClockToPaymentTime() {

        when(clock.instant())
                .thenReturn(PAYMENT_TIME);
    }

    private void assertOrderRemainsPending(UUID orderId) {

        VersionedOrder reloaded =
                service.getOrder(orderId);

        assertThat(reloaded.order().getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        assertThat(reloaded.version()).isZero();

        assertThat(reloaded.order().getUpdatedAt())
                .isEqualTo(EXPECTED_CREATION_TIME);

        assertThat(readDatabaseStatus(orderId))
                .isEqualTo("PENDING_PAYMENT");

        assertThat(readDatabaseVersion(orderId))
                .isZero();
    }

    private void assertImmutableAttributesUnchanged(
            Order original,
            Order updated
    ) {

        assertThat(updated.getId())
                .isEqualTo(original.getId());

        assertThat(updated.getCustomerId())
                .isEqualTo(original.getCustomerId());

        assertThat(updated.getCustomerEmail())
                .isEqualTo(original.getCustomerEmail());

        assertThat(updated.getItems())
                .isEqualTo(original.getItems());

        assertThat(updated.getTotalAmount())
                .isEqualTo(original.getTotalAmount());

        assertThat(updated.getCreatedAt())
                .isEqualTo(original.getCreatedAt());
    }

    private long countOrders() {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders",
                Long.class
        );
    }

    private long countOrderItems() {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM order_items",
                Long.class
        );
    }

    private String readDatabaseStatus(UUID orderId) {

        return jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?",
                String.class,
                orderId
        );
    }

    private long readDatabaseVersion(UUID orderId) {

        return jdbcTemplate.queryForObject(
                "SELECT version FROM orders WHERE id = ?",
                Long.class,
                orderId
        );
    }
}
