package com.hassefi.platform.order.domain.model;

import com.hassefi.platform.order.domain.exception.InvalidOrderStateException;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class Order {
    private final UUID id;
    private final UUID customerId;
    private final String customerEmail;
    private final List<OrderItem> items;
    private final Money totalAmount;
    private final Instant createdAt;

    private OrderStatus status;
    private Instant updatedAt;

    private Order(
            UUID id,
            UUID customerId,
            String customerEmail,
            List<OrderItem> items,
            Money totalAmount,
            OrderStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.customerId = customerId;
        this.customerEmail = customerEmail;
        this.items = items;
        this.totalAmount = totalAmount;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Order create(
            UUID customerId,
            String customerEmail,
            Currency currency,
            List<OrderItem> items,
            Instant now
    ) {
        Objects.requireNonNull(now, "Creation time is required");

        validateCustomer(customerId, customerEmail);

        List<OrderItem> immutableItems = validateItems(items);

        Money totalAmount = calculateTotal(
                currency,
                immutableItems
        );

        return new Order(
                UUID.randomUUID(),
                customerId,
                customerEmail.trim(),
                immutableItems,
                totalAmount,
                OrderStatus.PENDING_PAYMENT,
                now,
                now
        );
    }

    public static Order restore(
            UUID id,
            UUID customerId,
            String customerEmail,
            List<OrderItem> items,
            Money totalAmount,
            OrderStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {
        Objects.requireNonNull(id, "Order ID is required");
        Objects.requireNonNull(status, "Order status is required");
        Objects.requireNonNull(totalAmount, "Total amount is required");
        Objects.requireNonNull(createdAt, "Creation time is required");
        Objects.requireNonNull(updatedAt, "Update time is required");

        validateCustomer(customerId, customerEmail);

        List<OrderItem> immutableItems = validateItems(items);

        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException(
                    "Update time cannot precede creation time"
            );
        }

        Money calculatedTotal = calculateTotal(
                totalAmount.currency(),
                immutableItems
        );

        if (!calculatedTotal.equals(totalAmount)) {
            throw new IllegalArgumentException(
                    "Persisted order total does not match item subtotals"
            );
        }

        return new Order(
                id,
                customerId,
                customerEmail.trim(),
                immutableItems,
                totalAmount,
                status,
                createdAt,
                updatedAt
        );
    }

    private static void validateCustomer(
            UUID customerId,
            String customerEmail
    ) {
        Objects.requireNonNull(
                customerId,
                "Customer ID is required"
        );

        if (customerEmail == null || customerEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Customer email is required"
            );
        }

        if (customerEmail.trim().length() > 254) {
            throw new IllegalArgumentException(
                    "Customer email cannot exceed 254 characters"
            );
        }
    }

    private static List<OrderItem> validateItems(
            List<OrderItem> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException(
                    "Order must contain at least one item"
            );
        }

        return List.copyOf(items);
    }

    private static Money calculateTotal(
            Currency currency,
            List<OrderItem> items
    ) {
        Objects.requireNonNull(currency, "Currency is required");

        Money total = Money.zero(currency);

        for (OrderItem item : items) {
            total = total.add(item.subtotal());
        }

        return total;
    }

    public void markAsPaid(Instant now) {
        transactionTo(OrderStatus.PAID, now);
    }

    public void markAsPaymentFailed(Instant now) {
        transactionTo(OrderStatus.PAYMENT_FAILED, now);
    }

    private void transactionTo(OrderStatus targetStatus, Instant now) {
        Objects.requireNonNull(now, "Transaction time is required");

        if (status != OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderStateException(
                    "Cannot transaction order %s from %s to %s"
                            .formatted(id, status, targetStatus)
            );
        }

        if (now.isBefore(updatedAt)) {
            throw new IllegalArgumentException(
                    "Transaction time cannot precede last update"
            );
        }

        this.status = targetStatus;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public Money getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
