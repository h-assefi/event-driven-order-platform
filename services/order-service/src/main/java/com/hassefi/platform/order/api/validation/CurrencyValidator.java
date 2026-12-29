package com.hassefi.platform.order.api.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Currency;
import java.util.regex.Pattern;

public class CurrencyValidator
        implements ConstraintValidator<ValidCurrency, String> {

    private static final Pattern CURRENCY_CODE_PATTERN =
            Pattern.compile("[A-Z]{3}");

    @Override
    public boolean isValid(
            String value,
            ConstraintValidatorContext context
    ) {

        if (value == null || value.isBlank()) {
            return true;
        }

        if (!CURRENCY_CODE_PATTERN.matcher(value).matches()) {
            return false;
        }

        try {
            Currency currency = Currency.getInstance(value);

            return currency.getDefaultFractionDigits() >= 0;

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
