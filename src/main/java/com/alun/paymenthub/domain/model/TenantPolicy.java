package com.alun.paymenthub.domain.model;

import com.alun.paymenthub.domain.exception.DomainException;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Declarative commercial and routing policy per brand (tenant).
 * Centralizes brand rules observed across Grupo Alun without spreading if/else blocks.
 */
public enum TenantPolicy {

    ALURA(
            Tenant.ALURA,
            Set.of(PaymentMethod.CREDIT_CARD, PaymentMethod.PIX, PaymentMethod.NUPAY, PaymentMethod.PAYPAL),
            new BigDecimal("0.05"),
            true,
            Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            Map.of(
                    PaymentMethod.CREDIT_CARD, GatewayType.MALGA,
                    PaymentMethod.PIX, GatewayType.MALGA,
                    PaymentMethod.NUPAY, GatewayType.NUPAY,
                    PaymentMethod.PAYPAL, GatewayType.PAYPAL
            )
    ),

    FIAP(
            Tenant.FIAP,
            Set.of(PaymentMethod.CREDIT_CARD, PaymentMethod.PIX, PaymentMethod.NUPAY),
            new BigDecimal("0.05"),
            true,
            Set.of(1, 12, 18, 24),
            Map.of(
                    PaymentMethod.CREDIT_CARD, GatewayType.FIAP_LEGACY,
                    PaymentMethod.PIX, GatewayType.FIAP_LEGACY,
                    PaymentMethod.NUPAY, GatewayType.NUPAY
            )
    ),

    PM3(
            Tenant.PM3,
            Set.of(PaymentMethod.CREDIT_CARD, PaymentMethod.PIX, PaymentMethod.NUPAY),
            new BigDecimal("0.10"),
            true,
            Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            Map.of(
                    PaymentMethod.CREDIT_CARD, GatewayType.MALGA,
                    PaymentMethod.PIX, GatewayType.MALGA,
                    PaymentMethod.NUPAY, GatewayType.NUPAY
            )
    ),

    STARTSE(
            Tenant.STARTSE,
            Set.of(PaymentMethod.CREDIT_CARD, PaymentMethod.PIX),
            new BigDecimal("0.05"),
            false, // Observed in StartSe API: disabledDiscountPix=true when a coupon is applied
            Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            Map.of(
                    PaymentMethod.CREDIT_CARD, GatewayType.STARTSE_LEGACY,
                    PaymentMethod.PIX, GatewayType.STARTSE_LEGACY
            )
    ),

    LUMINA(
            Tenant.LUMINA,
            Set.of(PaymentMethod.CREDIT_CARD), // Observed on Lumina B2C: Credit Card only
            BigDecimal.ZERO,
            false,
            Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            Map.of(
                    PaymentMethod.CREDIT_CARD, GatewayType.MALGA
            )
    );

    private final Tenant tenant;
    private final Set<PaymentMethod> allowedMethods;
    private final BigDecimal pixDiscountRate;
    private final boolean pixDiscountAllowedWithCoupon;
    private final Set<Integer> allowedCreditCardInstallments;
    private final Map<PaymentMethod, GatewayType> gatewayRouting;

    TenantPolicy(
            Tenant tenant,
            Set<PaymentMethod> allowedMethods,
            BigDecimal pixDiscountRate,
            boolean pixDiscountAllowedWithCoupon,
            Set<Integer> allowedCreditCardInstallments,
            Map<PaymentMethod, GatewayType> gatewayRouting
    ) {
        this.tenant = tenant;
        this.allowedMethods = Set.copyOf(allowedMethods);
        this.pixDiscountRate = pixDiscountRate;
        this.pixDiscountAllowedWithCoupon = pixDiscountAllowedWithCoupon;
        this.allowedCreditCardInstallments = Set.copyOf(allowedCreditCardInstallments);
        this.gatewayRouting = new EnumMap<>(gatewayRouting);
    }

    public static TenantPolicy forTenant(Tenant tenant) {
        if (tenant == null) {
            throw new DomainException("Tenant is required");
        }
        return switch (tenant) {
            case ALURA -> ALURA;
            case FIAP -> FIAP;
            case PM3 -> PM3;
            case STARTSE -> STARTSE;
            case LUMINA -> LUMINA;
        };
    }

    public void validatePaymentMethodAndInstallments(PaymentMethod method, int installments) {
        if (method == null || !allowedMethods.contains(method)) {
            throw new DomainException("Payment method %s is not allowed for tenant %s".formatted(method, tenant));
        }
        if (installments < 1) {
            throw new DomainException("Installments must be at least 1");
        }
        switch (method) {
            case CREDIT_CARD -> {
                if (!allowedCreditCardInstallments.contains(installments)) {
                    throw new DomainException("Installments (%d) not allowed for %s on %s"
                            .formatted(installments, method, tenant));
                }
            }
            case NUPAY -> {
                if (installments > 24) {
                    throw new DomainException("Installments (%d) exceed maximum (24) for %s on %s"
                            .formatted(installments, method, tenant));
                }
            }
            case PIX, PAYPAL -> {
                if (installments > 1) {
                    throw new DomainException("Installments (%d) exceed maximum (1) for %s on %s"
                            .formatted(installments, method, tenant));
                }
            }
        }
    }

    public GatewayType resolveGateway(PaymentMethod method) {
        GatewayType gateway = gatewayRouting.get(method);
        if (gateway == null) {
            throw new DomainException("No gateway configured for %s on tenant %s".formatted(method, tenant));
        }
        return gateway;
    }

    public Tenant tenant() {
        return tenant;
    }

    public BigDecimal pixDiscountRate() {
        return pixDiscountRate;
    }

    public boolean isPixDiscountAllowedWithCoupon() {
        return pixDiscountAllowedWithCoupon;
    }

    public Set<Integer> allowedCreditCardInstallments() {
        return allowedCreditCardInstallments;
    }
}
