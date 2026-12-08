package com.alun.paymenthub.domain.model;

import java.math.BigDecimal;
import java.util.List;

public record PriceQuote(
        Tenant tenant,
        PaymentMethod paymentMethod,
        GatewayType routedGateway,
        BigDecimal subtotal,
        BigDecimal couponDiscount,
        BigDecimal pixDiscount,
        BigDecimal total,
        List<Installment> installments
) {
}
