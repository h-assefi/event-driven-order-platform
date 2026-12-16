package com.hassefi.platform.order.domain.model;

import java.util.Currency;
import java.util.Objects;

public record Money(long amount , Currency currency) {
    public Money {
        Objects.requireNonNull(currency, "Currency is required");

        if(amount < 0) {
            throw new IllegalArgumentException("Money amount cannot be negative");
        }
    }

    public static Money zero(Currency currency) {
        return new Money(0, currency);
    }

    public Money add(Money other) {
        Objects.requireNonNull(other, "Money is required");

        if(!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Cannot add different currencies");
        }

        return new Money(
                Math.addExact(amount, other.amount()),
                currency);
    }

    public Money multiply(int quantity) {
        if(quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }

        return new Money(
                Math.multiplyExact(amount,quantity),
                currency
        );
    }


}
