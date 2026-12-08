package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.domain.model.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record QuoteRequest(
        @NotNull(message = "paymentMethod is required")
        PaymentMethod paymentMethod,

        @NotNull(message = "basePrice is required")
        @DecimalMin(value = "0.01", message = "basePrice must be greater than zero")
        BigDecimal basePrice,

        BigDecimal couponDiscount,

        @Min(value = 1, message = "installments must be at least 1")
        int installments
) {
}
