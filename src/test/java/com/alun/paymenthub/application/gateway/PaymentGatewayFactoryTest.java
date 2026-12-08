package com.alun.paymenthub.application.gateway;

import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.exception.DomainException;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.FiapLegacyGatewayAdapter;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.MalgaCreditCardGatewayAdapter;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.MalgaPixGatewayAdapter;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.NuPayGatewayAdapter;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.PayPalGatewayAdapter;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.StartSeLegacyGatewayAdapter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentGatewayFactoryTest {

    private final PaymentGatewayFactory factory = new PaymentGatewayFactory(List.of(
            new MalgaCreditCardGatewayAdapter(),
            new MalgaPixGatewayAdapter(),
            new NuPayGatewayAdapter(),
            new PayPalGatewayAdapter(),
            new FiapLegacyGatewayAdapter(),
            new StartSeLegacyGatewayAdapter()
    ));

    @Test
    void shouldResolveExpectedAdapterForGatewayAndMethod() {
        PaymentGatewayPort cc = factory.resolve(GatewayType.MALGA, PaymentMethod.CREDIT_CARD);
        PaymentGatewayPort pix = factory.resolve(GatewayType.MALGA, PaymentMethod.PIX);
        PaymentGatewayPort nupay = factory.resolve(GatewayType.NUPAY, PaymentMethod.NUPAY);
        PaymentGatewayPort paypal = factory.resolve(GatewayType.PAYPAL, PaymentMethod.PAYPAL);
        PaymentGatewayPort fiapLegacy = factory.resolve(GatewayType.FIAP_LEGACY, PaymentMethod.PIX);
        PaymentGatewayPort startSeLegacy = factory.resolve(GatewayType.STARTSE_LEGACY, PaymentMethod.PIX);

        assertInstanceOf(MalgaCreditCardGatewayAdapter.class, cc);
        assertInstanceOf(MalgaPixGatewayAdapter.class, pix);
        assertInstanceOf(NuPayGatewayAdapter.class, nupay);
        assertInstanceOf(PayPalGatewayAdapter.class, paypal);
        assertInstanceOf(FiapLegacyGatewayAdapter.class, fiapLegacy);
        assertInstanceOf(StartSeLegacyGatewayAdapter.class, startSeLegacy);
    }

    @Test
    void shouldThrowDomainExceptionWhenNoAdapterSupportsCombination() {
        assertThrows(DomainException.class, () -> factory.resolve(GatewayType.BRAINTREE, PaymentMethod.CREDIT_CARD));
    }
}
