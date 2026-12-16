--liquibase formatted sql

--changeset platform:order-002

CREATE TABLE order_items
(
    order_id     UUID         NOT NULL,
    line_number  INTEGER      NOT NULL,
    product_id   UUID         NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    quantity     INTEGER      NOT NULL,
    unit_price   BIGINT       NOT NULL,

    CONSTRAINT pk_order_items
        PRIMARY KEY (order_id, line_number),

    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id)
            REFERENCES orders (id)
            ON DELETE CASCADE,

    CONSTRAINT chk_order_items_line_number
        CHECK (line_number > 0),

    CONSTRAINT chk_order_items_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_order_items_unit_price
        CHECK (unit_price > 0),

    CONSTRAINT chk_order_items_product_name
        CHECK (BTRIM(product_name) <> '')
);

--rollback DROP TABLE order_items;