--liquibase formatted sql

--changeset platform:order-001

Create table orders
(
    id             UUID         NOT NULL,
    customer_id    UUID         NOT NULL,
    customer_email varchar(254) NOT NULL,
    status         varchar(32)  not null,
    total_amount   bigint       not null,
    currency       varchar(3)   not null,
    created_at     timestamptz  not null,
    updated_at      timestamptz  not null,
    version        bigint       not null default 0,

    constraint pk_orders
    primary key (id),

    constraint chk_orders_status
    check (
        status in (
            'PENDING_PAYMENT',
                  'PAID',
                  'PAYMENT_FAILED'
            )
        ),

    constraint chk_orders_total_amount
        check ( total_amount > 0 ),

    constraint chk_orders_currency
        check ( currency ~ '^[A-Z]{3}$' ),

    constraint chk_orders_customer_email
        check (BTRIM(customer_email) <> ''),

    CONSTRAINT chk_orders_timestamps
        CHECK (updated_at >= created_at),

    CONSTRAINT chk_orders_version
        CHECK (version >= 0)
);

--rollback DROP TABLE orders;