--liquibase formatted sql

--changeset platform:order-003

CREATE INDEX idx_orders_customer_created_at
    ON orders (customer_id, created_at DESC);

--rollback DROP INDEX idx_orders_customer_created_at;