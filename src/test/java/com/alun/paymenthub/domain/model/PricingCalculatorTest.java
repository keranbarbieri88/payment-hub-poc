package com.alun.paymenthub.domain.model;

import com.alun.paymenthub.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PricingCalculatorTest {

    @Test
    void shouldApplyCouponAnd5PercentPixDiscountOnAlura() {
        // Alura Plus Cyber Sprint: 1464.00 - 292.80 = 1171.20; Pix 5% off = 1112.64
        PriceQuote quote = PricingCalculator.calculate(
                Tenant.ALURA,
                PaymentMethod.PIX,
                new BigDecimal("1464.00"),
                new BigDecimal("292.80"),
                1
        );

        assertEquals(new BigDecimal("1464.00"), quote.subtotal());
        assertEquals(new BigDecimal("292.80"), quote.couponDiscount());
        assertEquals(new BigDecimal("58.56"), quote.pixDiscount());
        assertEquals(new BigDecimal("1112.64"), quote.total());
        assertEquals(GatewayType.MALGA, quote.routedGateway());
        assertEquals(1, quote.installments().size());
    }

    @Test
    void shouldApply10PercentPixDiscountOnPm3() {
        // PM3 Membership: 3599.00 with 10% Pix off = 3239.10
        PriceQuote quote = PricingCalculator.calculate(
                Tenant.PM3,
                PaymentMethod.PIX,
                new BigDecimal("3599.00"),
                BigDecimal.ZERO,
                1
        );

        assertEquals(new BigDecimal("359.90"), quote.pixDiscount());
        assertEquals(new BigDecimal("3239.10"), quote.total());
    }

    @Test
    void shouldBlockPixDiscountWhenCouponIsAppliedOnStartSe() {
        // StartSe AI Leadership: 6000.00 - 3000.60 = 2999.40; Pix discount disabled with coupon
        PriceQuote quote = PricingCalculator.calculate(
                Tenant.STARTSE,
                PaymentMethod.PIX,
                new BigDecimal("6000.00"),
                new BigDecimal("3000.60"),
                1
        );

        assertEquals(new BigDecimal("0.00"), quote.pixDiscount());
        assertEquals(new BigDecimal("2999.40"), quote.total());
    }

    @Test
    void shouldDistributeRemainderCentsToFirstInstallmentSoSumMatchesTotal() {
        PriceQuote quote = PricingCalculator.calculate(
                Tenant.LUMINA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                3
        );

        assertEquals(3, quote.installments().size());
        assertEquals(new BigDecimal("33.34"), quote.installments().get(0).amount());
        assertEquals(new BigDecimal("33.33"), quote.installments().get(1).amount());
        assertEquals(new BigDecimal("33.33"), quote.installments().get(2).amount());

        BigDecimal sum = quote.installments().stream()
                .map(Installment::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(quote.total(), sum);
    }

    @Test
    void shouldRejectCouponGreaterOrEqualToSubtotal() {
        assertThrows(DomainException.class, () -> PricingCalculator.calculate(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("100.00"),
                new BigDecimal("100.00"),
                1
        ));
    }
}
