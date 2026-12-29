package com.hassefi.platform.order.api.validation;

import com.hassefi.platform.order.api.dto.request.PlaceOrderItemRequest;
import com.hassefi.platform.order.api.dto.request.PlaceOrderRequest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PlaceOrderRequestValidationTest {

    private static final UUID CUSTOMER_ID =
            UUID.fromString(
                    "10000000-0000-0000-0000-000000000001"
            );

    private static final UUID PRODUCT_ID =
            UUID.fromString(
                    "20000000-0000-0000-0000-000000000001"
            );

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    private static final String PRODUCT_NAME =
            "Mechanical Keyboard";

    private static ValidatorFactory validatorFactory;

    private static Validator validator;

    @BeforeAll
    static void initializeValidator() {

        validatorFactory =
                Validation.buildDefaultValidatorFactory();

        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {

        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    private static PlaceOrderRequest validRequest() {

        return new PlaceOrderRequest(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "EUR",
                validItems()
        );
    }

    private static PlaceOrderItemRequest validItem() {

        return new PlaceOrderItemRequest(
                PRODUCT_ID,
                PRODUCT_NAME,
                2,
                4999L
        );
    }

    private static List<PlaceOrderItemRequest> validItems() {

        return List.of(validItem());
    }

    private static PlaceOrderRequest requestWithEmail(
            String email
    ) {

        return new PlaceOrderRequest(
                CUSTOMER_ID,
                email,
                "EUR",
                validItems()
        );
    }

    private static PlaceOrderRequest requestWithCurrency(
            String currency
    ) {

        return new PlaceOrderRequest(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                currency,
                validItems()
        );
    }

    private static PlaceOrderRequest requestWithItems(
            List<PlaceOrderItemRequest> items
    ) {

        return new PlaceOrderRequest(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "EUR",
                items
        );
    }

    private static PlaceOrderRequest requestWithQuantity(
            Integer quantity
    ) {

        PlaceOrderItemRequest item = new PlaceOrderItemRequest(
                PRODUCT_ID,
                PRODUCT_NAME,
                quantity,
                4999L
        );

        return requestWithItems(List.of(item));
    }

    private static PlaceOrderRequest requestWithUnitPrice(
            Long unitPrice
    ) {

        PlaceOrderItemRequest item = new PlaceOrderItemRequest(
                PRODUCT_ID,
                PRODUCT_NAME,
                2,
                unitPrice
        );

        return requestWithItems(List.of(item));
    }

    private static void assertViolation(
            PlaceOrderRequest request,
            String expectedProperty
    ) {

        assertThat(validator.validate(request))
                .extracting(
                        violation ->
                                violation.getPropertyPath().toString()
                )
                .contains(expectedProperty);
    }

    // T01
    @Test
    void shouldAcceptValidRequest() {

        assertThat(validator.validate(validRequest()))
                .isEmpty();
    }

    // T02
    @Test
    void shouldRejectMissingCustomerId() {

        PlaceOrderRequest request = new PlaceOrderRequest(
                null,
                CUSTOMER_EMAIL,
                "EUR",
                validItems()
        );

        assertViolation(request, "customerId");
    }

    // T03
    @Test
    void shouldRejectBlankCustomerEmail() {

        assertViolation(
                requestWithEmail(" "),
                "customerEmail"
        );
    }

    // T04
    @Test
    void shouldRejectInvalidCustomerEmail() {

        assertViolation(
                requestWithEmail("invalid-email"),
                "customerEmail"
        );
    }

    // T05
    @Test
    void shouldRejectCustomerEmailExceedingMaximumLength() {

        String email = "a".repeat(255) + "@example.com";

        assertThat(validator.validate(requestWithEmail(email)))
                .anySatisfy(violation -> {

                    assertThat(violation.getPropertyPath().toString())
                            .isEqualTo("customerEmail");

                    assertThat(violation.getConstraintDescriptor()
                            .getAnnotation()
                            .annotationType()
                            .getSimpleName())
                            .isEqualTo("Size");
                });
    }

    // T06
    @Test
    void shouldRejectMissingCurrency() {

        assertViolation(
                requestWithCurrency(null),
                "currency"
        );
    }

    // T07
    @Test
    void shouldRejectLowercaseCurrency() {

        assertViolation(
                requestWithCurrency("eur"),
                "currency"
        );
    }

    // T08
    @Test
    void shouldRejectUnknownCurrency() {

        assertViolation(
                requestWithCurrency("ABC"),
                "currency"
        );
    }

    // T09
    @Test
    void shouldRejectPseudoCurrency() {

        assertViolation(
                requestWithCurrency("XXX"),
                "currency"
        );
    }

    // T10
    @Test
    void shouldAcceptCurrencyWithZeroFractionDigits() {

        assertThat(
                validator.validate(requestWithCurrency("JPY"))
        ).isEmpty();
    }

    // T11
    @Test
    void shouldAcceptCurrencyWithThreeFractionDigits() {

        assertThat(
                validator.validate(requestWithCurrency("KWD"))
        ).isEmpty();
    }

    // T12
    @Test
    void shouldRejectNullItemList() {

        assertViolation(
                requestWithItems(null),
                "items"
        );
    }

    // T13
    @Test
    void shouldRejectEmptyItemList() {

        assertViolation(
                requestWithItems(List.of()),
                "items"
        );
    }

    // T14
    @Test
    void shouldRejectNullItemElement() {

        PlaceOrderRequest request = requestWithItems(
                Collections.singletonList(null)
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation -> {

                    assertThat(violation.getPropertyPath().toString())
                            .startsWith("items[0]");

                    assertThat(violation.getConstraintDescriptor()
                            .getAnnotation()
                            .annotationType()
                            .getSimpleName())
                            .isEqualTo("NotNull");
                });
    }

    // T15
    @Test
    void shouldRejectMissingProductId() {

        PlaceOrderItemRequest item = new PlaceOrderItemRequest(
                null,
                PRODUCT_NAME,
                2,
                4999L
        );

        assertViolation(
                requestWithItems(List.of(item)),
                "items[0].productId"
        );
    }

    // T16
    @Test
    void shouldRejectBlankProductName() {

        PlaceOrderItemRequest item = new PlaceOrderItemRequest(
                PRODUCT_ID,
                " ",
                2,
                4999L
        );

        assertViolation(
                requestWithItems(List.of(item)),
                "items[0].productName"
        );
    }

    // T17
    @Test
    void shouldRejectProductNameExceedingMaximumLength() {

        PlaceOrderItemRequest item = new PlaceOrderItemRequest(
                PRODUCT_ID,
                "a".repeat(256),
                2,
                4999L
        );

        assertViolation(
                requestWithItems(List.of(item)),
                "items[0].productName"
        );
    }

    // T18
    @Test
    void shouldRejectMissingQuantity() {

        assertViolation(
                requestWithQuantity(null),
                "items[0].quantity"
        );
    }

    // T19
    @Test
    void shouldRejectZeroQuantity() {

        assertViolation(
                requestWithQuantity(0),
                "items[0].quantity"
        );
    }

    // T20
    @Test
    void shouldRejectNegativeQuantity() {

        assertViolation(
                requestWithQuantity(-1),
                "items[0].quantity"
        );
    }

    // T21
    @Test
    void shouldRejectMissingUnitPrice() {

        assertViolation(
                requestWithUnitPrice(null),
                "items[0].unitPrice"
        );
    }

    // T22
    @Test
    void shouldRejectZeroUnitPrice() {

        assertViolation(
                requestWithUnitPrice(0L),
                "items[0].unitPrice"
        );
    }

    // T23
    @Test
    void shouldRejectNegativeUnitPrice() {

        assertViolation(
                requestWithUnitPrice(-100L),
                "items[0].unitPrice"
        );
    }

    // T24
    @Test
    void shouldReportMultipleNestedViolations() {

        PlaceOrderItemRequest invalidItem =
                new PlaceOrderItemRequest(
                        null,
                        "",
                        0,
                        -100L
                );

        PlaceOrderRequest request = new PlaceOrderRequest(
                CUSTOMER_ID,
                "invalid-email",
                "ABC",
                List.of(validItem(), invalidItem)
        );

        Set<ConstraintViolation<PlaceOrderRequest>> violations =
                validator.validate(request);

        assertThat(violations)
                .extracting(
                        violation ->
                                violation.getPropertyPath().toString()
                )
                .contains(
                        "customerEmail",
                        "currency",
                        "items[1].productId",
                        "items[1].productName",
                        "items[1].quantity",
                        "items[1].unitPrice"
                );
    }
}
