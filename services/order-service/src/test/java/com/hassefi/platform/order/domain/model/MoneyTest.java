package com.hassefi.platform.order.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Currency;

import static org.junit.jupiter.api.Assertions.*;

public class MoneyTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency EUR = Currency.getInstance("EUR");

    @Test
    void shouldAddMoneyWithSameCurrency(){
        var first = new Money(1000, EUR);
        var second = new Money(2500, EUR);

        assertEquals(new Money(3500, EUR), first.add(second));
    }

    @Test
    void shouldRejectDifferentCurrencies(){
        var first = new Money(1000, EUR);
        var second = new Money(1000, USD);

        assertThrows(
                IllegalArgumentException.class,
                () -> first.add(second));
    }

    @Test
    void shouldMultiplyMoneyByQuantity(){
        var money = new Money(1999, EUR);

        assertEquals(new Money(5997, EUR), money.multiply(3));
    }

    @Test
    void shouldRejectNegativeAmount(){
        assertThrows(
                IllegalArgumentException.class,
                () -> new Money(-100, EUR)
        );
    }

    @Test
    void shouldRejectNonPositiveQuantity(){
        var money = new Money(1000, EUR);

        assertThrows(
                IllegalArgumentException.class,
                ()-> money.multiply(0)
        );

        assertThrows(
                IllegalArgumentException.class,
                ()-> money.multiply(-1)
        );
    }

    @Test
    void shouldDetectAdditionOverflow(){
        var money = new Money(Long.MAX_VALUE, EUR);

        assertThrows(
                ArithmeticException.class,
                ()->money.add(new Money(1, EUR))
        );
    }

    @Test
    void shouldDetectMultiplicationOverflow(){
        var money = new Money(Long.MAX_VALUE, EUR);

        assertThrows(
                ArithmeticException.class,
                ()->money.multiply(2)
        );
    }

    @Test
    void shouldCreateZeroMoney(){
        assertEquals(new Money(0, EUR), Money.zero(EUR));
    }
}
