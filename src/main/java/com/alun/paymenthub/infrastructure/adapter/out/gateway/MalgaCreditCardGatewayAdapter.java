package com.alun.paymenthub.infrastructure.adapter.out.gateway;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.gateway.GatewayChargeResult;
import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MalgaCreditCardGatewayAdapter implements PaymentGatewayPort {

    @Override
    public boolean supports(GatewayType gateway, PaymentMethod method) {
        return gateway == GatewayType.MALGA && method == PaymentMethod.CREDIT_CARD;
    }

    @Override
    public GatewayChargeResult charge(GatewayChargeCommand command) {
        return new GatewayChargeResult.Approved(GatewayType.MALGA, "malga_cc_" + UUID.randomUUID());
    }
}
