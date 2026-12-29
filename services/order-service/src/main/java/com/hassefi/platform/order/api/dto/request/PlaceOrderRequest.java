package com.hassefi.platform.order.api.dto.request;

import com.hassefi.platform.order.api.validation.ValidCurrency;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.UUID;

public record PlaceOrderRequest(

        @NotNull(message = "Customer ID is required")
        UUID customerId,

        @NotBlank(message = "Customer email is required")
        @Email(message = "Customer email must be valid")
        @Size(
                max = 254,
                message = "Customer email must not exceed 254 characters"
        )
        String customerEmail,

        @NotBlank(message = "Currency is required")
        @ValidCurrency
        String currency,

        @NotEmpty(message = "At least one order item is required")
        List<
                @NotNull(message = "Order item must not be null")
                @Valid PlaceOrderItemRequest
                > items

) {
}
