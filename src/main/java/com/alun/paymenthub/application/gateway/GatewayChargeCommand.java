package com.alun.paymenthub.application.gateway;

import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.Tenant;

import java.math.BigDecimal;

public record GatewayChargeCommand(
        Tenant tenant,
        PaymentMethod paymentMethod,
        BigDecimal amount,
        int installments,
        String idempotencyKey
) {
}
