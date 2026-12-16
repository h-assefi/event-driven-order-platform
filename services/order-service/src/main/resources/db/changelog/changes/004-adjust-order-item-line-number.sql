--liquibase formatted sql

--changeset platform:order-004

ALTER TABLE order_items
DROP CONSTRAINT chk_order_items_line_number;

ALTER TABLE order_items
    ADD CONSTRAINT chk_order_items_line_number
        CHECK (line_number >= 0);

--rollback ALTER TABLE order_items DROP CONSTRAINT chk_order_items_line_number;
--rollback ALTER TABLE order_items ADD CONSTRAINT chk_order_items_line_number CHECK (line_number > 0);