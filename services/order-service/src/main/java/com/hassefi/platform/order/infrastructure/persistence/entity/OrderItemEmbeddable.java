package com.hassefi.platform.order.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.UUID;

@Embeddable
public class OrderItemEmbeddable {

    @Column(
            name = "product_id",
            nullable = false
    )
    private UUID productId;

    @Column(
            name = "product_name",
            nullable = false,
            length = 255
    )
    private String productName;

    @Column(
            name = "quantity",
            nullable = false
    )
    private int quantity;

    @Column(
            name = "unit_price",
            nullable = false
    )
    private long unitPrice;

    protected OrderItemEmbeddable() {
        // Required by JPA
    }

    public OrderItemEmbeddable(
            UUID productId,
            String productName,
            int quantity,
            long unitPrice
    ) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getUnitPrice() {
        return unitPrice;
    }
}