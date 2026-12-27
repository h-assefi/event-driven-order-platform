package com.hassefi.platform.order.application.service;

import com.hassefi.platform.order.domain.exception.ConcurrentOrderModificationException;
import com.hassefi.platform.order.domain.exception.InvalidOrderStateException;
import com.hassefi.platform.order.domain.exception.OrderNotFoundException;
import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.domain.repository.OrderRepository;
import com.hassefi.platform.order.domain.repository.VersionedOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderApplicationServiceTest {

    private static final Instant CREATED_AT =
            Instant.parse("2026-01-01T10:00:00Z");

    private static final Instant NOW =
            Instant.parse("2026-01-01T10:00:30.123456789Z");

    private static final Instant EXPECTED_NOW =
            NOW.truncatedTo(ChronoUnit.MICROS);

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Currency USD =
            Currency.getInstance("USD");

    private static final UUID CUSTOMER_ID =
            UUID.fromString(
                    "10000000-0000-0000-0000-000000000001"
            );

    private static final UUID PRODUCT_ID =
            UUID.fromString(
                    "20000000-0000-0000-0000-000000000001"
            );

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    @Mock
    private OrderRepository orderRepository;

    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        service = new OrderApplicationService(
                orderRepository,
                clock
        );
    }

    // T01
    @Test
    void shouldPlaceOrderSuccessfully() {

        when(orderRepository.insert(any(Order.class)))
                .thenAnswer(invocation ->
                        new VersionedOrder(
                                invocation.getArgument(0),
                                0L
                        )
                );

        VersionedOrder result = service.placeOrder(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                EUR,
                createItems()
        );

        Order order = result.order();

        assertThat(order.getId()).isNotNull();
        assertThat(order.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(order.getCustomerEmail()).isEqualTo(CUSTOMER_EMAIL);
        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        assertThat(order.getTotalAmount())
                .isEqualTo(new Money(9998L, EUR));

        assertThat(order.getItems()).isEqualTo(createItems());
        assertThat(result.version()).isZero();

        verify(orderRepository).insert(order);
        verifyNoMoreInteractions(orderRepository);
    }

    // T02
    @Test
    void shouldNormalizeCreationTimestampToMicroseconds() {

        when(orderRepository.insert(any(Order.class)))
                .thenAnswer(invocation ->
                        new VersionedOrder(
                                invocation.getArgument(0),
                                0L
                        )
                );

        VersionedOrder result = service.placeOrder(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                EUR,
                createItems()
        );

        assertThat(result.order().getCreatedAt())
                .isEqualTo(EXPECTED_NOW);

        assertThat(result.order().getUpdatedAt())
                .isEqualTo(EXPECTED_NOW);

        verify(orderRepository).insert(any(Order.class));
    }

    // T03
    @Test
    void shouldRetrieveExistingOrder() {

        Order order = createPendingOrder();

        VersionedOrder stored =
                new VersionedOrder(order, 0L);

        when(orderRepository.findById(order.getId()))
                .thenReturn(Optional.of(stored));

        VersionedOrder result =
                service.getOrder(order.getId());

        assertThat(result).isSameAs(stored);

        verify(orderRepository).findById(order.getId());
        verifyNoMoreInteractions(orderRepository);
    }

    // T04
    @Test
    void shouldRejectRetrievingMissingOrder() {

        UUID orderId = UUID.randomUUID();

        when(orderRepository.findById(orderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOrder(orderId))
                .isInstanceOf(OrderNotFoundException.class);

        verify(orderRepository).findById(orderId);
        verifyNoMoreInteractions(orderRepository);
    }

    // T05
    @Test
    void shouldAuthorizePaymentSuccessfully() {

        Order order = createPendingOrder();

        mockExistingOrder(order, 0L);
        mockSuccessfulUpdate();

        VersionedOrder result = service.authorizePayment(
                order.getId(),
                order.getTotalAmount()
        );

        assertThat(result.order().getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(result.order().getUpdatedAt())
                .isEqualTo(EXPECTED_NOW);

        assertThat(result.order().getCreatedAt())
                .isEqualTo(CREATED_AT);

        assertThat(result.version()).isEqualTo(1L);

        verify(orderRepository).update(
                argThat(snapshot ->
                        snapshot.version() == 0L
                                && snapshot.order().getStatus()
                                == OrderStatus.PAID
                )
        );
    }

    // T06
    @Test
    void shouldDeclinePaymentSuccessfully() {

        Order order = createPendingOrder();

        mockExistingOrder(order, 0L);
        mockSuccessfulUpdate();

        VersionedOrder result = service.declinePayment(
                order.getId(),
                order.getTotalAmount()
        );

        assertThat(result.order().getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        assertThat(result.order().getUpdatedAt())
                .isEqualTo(EXPECTED_NOW);

        assertThat(result.version()).isEqualTo(1L);

        verify(orderRepository).update(
                argThat(snapshot ->
                        snapshot.version() == 0L
                                && snapshot.order().getStatus()
                                == OrderStatus.PAYMENT_FAILED
                )
        );
    }

    // T07
    @Test
    void shouldRejectAuthorizationForMissingOrder() {

        UUID orderId = UUID.randomUUID();

        when(orderRepository.findById(orderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.authorizePayment(
                        orderId,
                        new Money(9998L, EUR)
                )
        ).isInstanceOf(OrderNotFoundException.class);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T08
    @Test
    void shouldRejectDeclineForMissingOrder() {

        UUID orderId = UUID.randomUUID();

        when(orderRepository.findById(orderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.declinePayment(
                        orderId,
                        new Money(9998L, EUR)
                )
        ).isInstanceOf(OrderNotFoundException.class);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T09
    @Test
    void shouldRejectAuthorizationWithIncorrectAmount() {

        Order order = createPendingOrder();

        mockExistingOrder(order, 0L);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        order.getId(),
                        new Money(100L, EUR)
                )
        ).matches(exception ->
                exception.getClass().getSimpleName()
                        .equals("PaymentMismatchException")
        );

        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T10
    @Test
    void shouldRejectAuthorizationWithIncorrectCurrency() {

        Order order = createPendingOrder();

        mockExistingOrder(order, 0L);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        order.getId(),
                        new Money(9998L, USD)
                )
        ).matches(exception ->
                exception.getClass().getSimpleName()
                        .equals("PaymentMismatchException")
        );

        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T11
    @Test
    void shouldRejectDeclineWithIncorrectAmount() {

        Order order = createPendingOrder();

        mockExistingOrder(order, 0L);

        assertThatThrownBy(() ->
                service.declinePayment(
                        order.getId(),
                        new Money(100L, EUR)
                )
        ).matches(exception ->
                exception.getClass().getSimpleName()
                        .equals("PaymentMismatchException")
        );

        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T12
    @Test
    void shouldHandleDuplicateAuthorizationIdempotently() {

        Order order = createPendingOrder();

        Instant paymentTime = CREATED_AT.plusSeconds(10);

        order.markAsPaid(paymentTime);

        mockExistingOrder(order, 1L);

        VersionedOrder result = service.authorizePayment(
                order.getId(),
                order.getTotalAmount()
        );

        assertThat(result.order().getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(result.order().getUpdatedAt())
                .isEqualTo(paymentTime);

        assertThat(result.version()).isEqualTo(1L);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T13
    @Test
    void shouldHandleDuplicateDeclineIdempotently() {

        Order order = createPendingOrder();

        Instant paymentTime = CREATED_AT.plusSeconds(10);

        order.markAsPaymentFailed(paymentTime);

        mockExistingOrder(order, 1L);

        VersionedOrder result = service.declinePayment(
                order.getId(),
                order.getTotalAmount()
        );

        assertThat(result.order().getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        assertThat(result.order().getUpdatedAt())
                .isEqualTo(paymentTime);

        assertThat(result.version()).isEqualTo(1L);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T14
    @Test
    void shouldRejectConflictingPaymentOutcomes() {

        Order paidOrder = createPendingOrder();
        paidOrder.markAsPaid(CREATED_AT.plusSeconds(10));

        Order failedOrder = createPendingOrder();
        failedOrder.markAsPaymentFailed(
                CREATED_AT.plusSeconds(10)
        );

        mockExistingOrder(paidOrder, 1L);
        mockExistingOrder(failedOrder, 1L);

        assertThatThrownBy(() ->
                service.declinePayment(
                        paidOrder.getId(),
                        paidOrder.getTotalAmount()
                )
        ).isInstanceOf(InvalidOrderStateException.class);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        failedOrder.getId(),
                        failedOrder.getTotalAmount()
                )
        ).isInstanceOf(InvalidOrderStateException.class);

        assertThat(paidOrder.getStatus())
                .isEqualTo(OrderStatus.PAID);

        assertThat(failedOrder.getStatus())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);

        verify(orderRepository, never())
                .update(any(VersionedOrder.class));
    }

    // T15
    @Test
    void shouldPropagateConcurrentModificationException() {

        Order order = createPendingOrder();

        mockExistingOrder(order, 0L);

        ConcurrentOrderModificationException conflict =
                new ConcurrentOrderModificationException(
                        order.getId(),
                        0L,
                        1L
                );

        when(orderRepository.update(any(VersionedOrder.class)))
                .thenThrow(conflict);

        assertThatThrownBy(() ->
                service.authorizePayment(
                        order.getId(),
                        order.getTotalAmount()
                )
        ).isSameAs(conflict);

        verify(orderRepository).update(any(VersionedOrder.class));
    }

    private List<OrderItem> createItems() {

        return List.of(
                new OrderItem(
                        PRODUCT_ID,
                        "Mechanical Keyboard",
                        2,
                        new Money(4999L, EUR)
                )
        );
    }

    private Order createPendingOrder() {

        return Order.create(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                EUR,
                createItems(),
                CREATED_AT
        );
    }

    private void mockExistingOrder(Order order, long version) {

        when(orderRepository.findById(order.getId()))
                .thenReturn(
                        Optional.of(
                                new VersionedOrder(order, version)
                        )
                );
    }

    private void mockSuccessfulUpdate() {

        when(orderRepository.update(any(VersionedOrder.class)))
                .thenAnswer(invocation -> {

                    VersionedOrder requested =
                            invocation.getArgument(0);

                    return new VersionedOrder(
                            requested.order(),
                            requested.version() + 1
                    );
                });
    }
}
