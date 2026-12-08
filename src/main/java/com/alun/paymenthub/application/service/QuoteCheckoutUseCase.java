package com.alun.paymenthub.application.service;

import com.alun.paymenthub.application.gateway.PaymentGatewayFactory;
import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.PriceQuote;
import com.alun.paymenthub.domain.model.PricingCalculator;
import com.alun.paymenthub.domain.model.Tenant;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Direct UseCase (no redundant interface) for checkout quoting and gateway resolution.
 */
@Service
public class QuoteCheckoutUseCase {

    private final PaymentGatewayFactory gatewayFactory;

    public QuoteCheckoutUseCase(PaymentGatewayFactory gatewayFactory) {
        this.gatewayFactory = gatewayFactory;
    }

    public QuoteResult quote(
            Tenant tenant,
            PaymentMethod method,
            BigDecimal basePrice,
            BigDecimal couponDiscountAmount,
            int installments
    ) {
        PriceQuote quote = PricingCalculator.calculate(tenant, method, basePrice, couponDiscountAmount, installments);
        PaymentGatewayPort resolvedAdapter = gatewayFactory.resolve(quote.routedGateway(), method);
        return new QuoteResult(quote, resolvedAdapter.getClass().getSimpleName());
    }

    public record QuoteResult(PriceQuote quote, String adapterName) {
    }
}
