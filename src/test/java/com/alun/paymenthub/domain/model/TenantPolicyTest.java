package com.alun.paymenthub.domain.model;

import com.alun.paymenthub.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TenantPolicyTest {

    @Test
    void shouldRouteAluraPaymentMethodsToExpectedGateways() {
        TenantPolicy alura = TenantPolicy.forTenant(Tenant.ALURA);

        assertEquals(GatewayType.MALGA, alura.resolveGateway(PaymentMethod.CREDIT_CARD));
        assertEquals(GatewayType.MALGA, alura.resolveGateway(PaymentMethod.PIX));
        assertEquals(GatewayType.NUPAY, alura.resolveGateway(PaymentMethod.NUPAY));
        assertEquals(GatewayType.PAYPAL, alura.resolveGateway(PaymentMethod.PAYPAL));
    }

    @Test
    void shouldRouteFiapAndStartSeToLegacyGatewaysUntilMigratedToMalga() {
        TenantPolicy fiap = TenantPolicy.forTenant(Tenant.FIAP);
        TenantPolicy startSe = TenantPolicy.forTenant(Tenant.STARTSE);

        assertEquals(GatewayType.FIAP_LEGACY, fiap.resolveGateway(PaymentMethod.CREDIT_CARD));
        assertEquals(GatewayType.FIAP_LEGACY, fiap.resolveGateway(PaymentMethod.PIX));
        assertEquals(GatewayType.NUPAY, fiap.resolveGateway(PaymentMethod.NUPAY));
        assertEquals(GatewayType.STARTSE_LEGACY, startSe.resolveGateway(PaymentMethod.CREDIT_CARD));
        assertEquals(GatewayType.STARTSE_LEGACY, startSe.resolveGateway(PaymentMethod.PIX));
    }

    @Test
    void shouldRejectPixAndNuPayForLumina() {
        TenantPolicy lumina = TenantPolicy.forTenant(Tenant.LUMINA);

        assertThrows(DomainException.class, () -> lumina.validatePaymentMethodAndInstallments(PaymentMethod.PIX, 1));
        assertThrows(DomainException.class, () -> lumina.validatePaymentMethodAndInstallments(PaymentMethod.NUPAY, 12));
    }

    @Test
    void shouldEnforceInstallmentLimitsPerMethod() {
        TenantPolicy pm3 = TenantPolicy.forTenant(Tenant.PM3);

        pm3.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 12);
        pm3.validatePaymentMethodAndInstallments(PaymentMethod.NUPAY, 24);

        assertThrows(DomainException.class, () -> pm3.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 13));
        assertThrows(DomainException.class, () -> pm3.validatePaymentMethodAndInstallments(PaymentMethod.PIX, 2));
    }

    @Test
    void shouldAllowOnlyClosedInstallmentPlansForFiapCreditCard() {
        TenantPolicy fiap = TenantPolicy.forTenant(Tenant.FIAP);

        fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 1);
        fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 12);
        fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 18);
        fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 24);

        assertThrows(DomainException.class, () -> fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 15));
        assertThrows(DomainException.class, () -> fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 6));
        assertThrows(DomainException.class, () -> fiap.validatePaymentMethodAndInstallments(PaymentMethod.CREDIT_CARD, 25));
    }
}
