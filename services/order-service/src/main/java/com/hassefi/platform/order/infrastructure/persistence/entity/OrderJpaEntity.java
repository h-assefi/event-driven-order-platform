package com.hassefi.platform.order.infrastructure.persistence.entity;

import com.hassefi.platform.order.domain.model.OrderStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class OrderJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(
            name = "customer_email",
            nullable = false,
            length = 254,
            updatable = false
    )
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private OrderStatus status;

    @Column(
            name = "total_amount",
            nullable = false,
            updatable = false
    )
    private long totalAmount;

    @Column(
            name = "currency",
            nullable = false,
            length = 3,
            updatable = false
    )
    private String currency;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "order_items",
            joinColumns = @JoinColumn(
                    name = "order_id",
                    nullable = false
            )
    )
    @OrderColumn(name = "line_number", nullable = false)
    private List<OrderItemEmbeddable> items = new ArrayList<>();

    protected OrderJpaEntity() {
        // Required by JPA
    }

    public OrderJpaEntity(
            UUID id,
            UUID customerId,
            String customerEmail,
            OrderStatus status,
            long totalAmount,
            String currency,
            Instant createdAt,
            Instant updatedAt,
            List<OrderItemEmbeddable> items
    ) {
        this.id = id;
        this.customerId = customerId;
        this.customerEmail = customerEmail;
        this.status = status;
        this.totalAmount = totalAmount;
        this.currency = currency;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.items = new ArrayList<>(items);
    }

    public void updateState(
            OrderStatus status,
            Instant updatedAt
    ) {
        this.status = status;
        this.updatedAt = updatedAt;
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

    public OrderStatus getStatus() {
        return status;
    }

    public long getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public List<OrderItemEmbeddable> getItems() {
        return List.copyOf(items);
    }
}