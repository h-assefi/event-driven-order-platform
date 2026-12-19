package com.hassefi.platform.order.application.service;

import com.hassefi.platform.order.domain.exception.OrderNotFoundException;
import com.hassefi.platform.order.domain.exception.PaymentMismatchException;
import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.domain.repository.OrderRepository;
import com.hassefi.platform.order.domain.repository.VersionedOrder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

@Service
public class OrderApplicationService {

    private final OrderRepository orderRepository;
    private final Clock clock;


    public OrderApplicationService(OrderRepository orderRepository, Clock clock) {
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Transactional
    public VersionedOrder placeOrder(
            UUID customerId,
            String customerEmail,
            Currency currency,
            List<OrderItem> items
    ) {
        Order order = Order.create(
                customerId,
                customerEmail,
                currency,
                items,
                now()
        );

        return orderRepository.insert(order);
    }

    @Transactional(readOnly = true)
    public VersionedOrder getOrder(UUID orderId) {
        return findRequiredOrder(orderId);
    }

    @Transactional
    public VersionedOrder authorizePayment(
            UUID orderId,
            Money paymentAmount) {

        VersionedOrder snapshot = findRequiredOrder(orderId);
        Order order = snapshot.order();

        validatePayment(order, paymentAmount);

        if (order.getStatus() == OrderStatus.PAID) {
            return snapshot;
        }

        order.markAsPaid(now());

        return orderRepository.update(snapshot);
    }

    public VersionedOrder declinePayment(
            UUID orderId,
            Money paymentAmount
    ){
        VersionedOrder snapshot = findRequiredOrder(orderId);
        Order order = snapshot.order();

        validatePayment(order, paymentAmount);

        if(order.getStatus() == OrderStatus.PAYMENT_FAILED) {
            return snapshot;
        }

        order.markAsPaymentFailed(now());

        return orderRepository.update(snapshot);
    }

    private void validatePayment(Order order, Money paymentAmount) {
        if (!order.getTotalAmount().equals(paymentAmount)) {
            throw new PaymentMismatchException(
                    order.getId(),
                    order.getTotalAmount(),
                    paymentAmount
            );
        }
    }

    private VersionedOrder findRequiredOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(
                        () -> new OrderNotFoundException(orderId)
                );
    }

    private Instant now() {
        return ApplicationTime.now(clock);
    }
}
