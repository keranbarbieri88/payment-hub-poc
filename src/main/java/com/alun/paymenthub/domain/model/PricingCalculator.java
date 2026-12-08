package com.alun.paymenthub.domain.model;

import com.alun.paymenthub.domain.exception.DomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure financial calculator using BigDecimal with explicit HALF_UP rounding.
 * Guarantees that the sum of installments matches the final total to the cent.
 */
public final class PricingCalculator {

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private PricingCalculator() {
    }

    public static PriceQuote calculate(
            Tenant tenant,
            PaymentMethod method,
            BigDecimal basePrice,
            BigDecimal couponDiscountAmount,
            int installmentCount
    ) {
        if (basePrice == null || basePrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException("Base price must be greater than zero");
        }
        TenantPolicy policy = TenantPolicy.forTenant(tenant);
        policy.validatePaymentMethodAndInstallments(method, installmentCount);

        BigDecimal subtotal = basePrice.setScale(SCALE, ROUNDING);
        BigDecimal couponDiscount = sanitizeCouponDiscount(subtotal, couponDiscountAmount);
        BigDecimal afterCoupon = subtotal.subtract(couponDiscount);

        boolean hasCoupon = couponDiscount.compareTo(BigDecimal.ZERO) > 0;
        BigDecimal pixDiscount = calculatePixDiscount(policy, method, afterCoupon, hasCoupon);
        BigDecimal total = afterCoupon.subtract(pixDiscount).setScale(SCALE, ROUNDING);

        List<Installment> installments = buildInstallments(total, installmentCount);
        GatewayType gateway = policy.resolveGateway(method);

        return new PriceQuote(
                tenant,
                method,
                gateway,
                subtotal,
                couponDiscount,
                pixDiscount,
                total,
                List.copyOf(installments)
        );
    }

    private static BigDecimal sanitizeCouponDiscount(BigDecimal subtotal, BigDecimal couponDiscountAmount) {
        if (couponDiscountAmount == null || couponDiscountAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        BigDecimal scaled = couponDiscountAmount.setScale(SCALE, ROUNDING);
        if (scaled.compareTo(subtotal) >= 0) {
            throw new DomainException("Coupon discount cannot be greater than or equal to subtotal");
        }
        return scaled;
    }

    private static BigDecimal calculatePixDiscount(
            TenantPolicy policy,
            PaymentMethod method,
            BigDecimal amountAfterCoupon,
            boolean hasCoupon
    ) {
        if (method != PaymentMethod.PIX || policy.pixDiscountRate().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        if (hasCoupon && !policy.isPixDiscountAllowedWithCoupon()) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        return amountAfterCoupon.multiply(policy.pixDiscountRate()).setScale(SCALE, ROUNDING);
    }

    private static List<Installment> buildInstallments(BigDecimal total, int count) {
        if (count == 1) {
            return List.of(new Installment(1, total));
        }
        BigDecimal divisor = BigDecimal.valueOf(count);
        BigDecimal baseInstallment = total.divide(divisor, SCALE, RoundingMode.DOWN);
        BigDecimal remainder = total.subtract(baseInstallment.multiply(divisor));

        List<Installment> result = new ArrayList<>(count);
        // Add any rounding remainder cents to the first installment so sum(installments) == total
        result.add(new Installment(1, baseInstallment.add(remainder)));
        for (int i = 2; i <= count; i++) {
            result.add(new Installment(i, baseInstallment));
        }
        return result;
    }
}
