package com.alun.paymenthub.infrastructure.adapter.out.gateway;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.gateway.GatewayChargeResult;
import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MalgaPixGatewayAdapter implements PaymentGatewayPort {

    @Override
    public boolean supports(GatewayType gateway, PaymentMethod method) {
        return gateway == GatewayType.MALGA && method == PaymentMethod.PIX;
    }

    @Override
    public GatewayChargeResult charge(GatewayChargeCommand command) {
        String txId = "malga_pix_" + UUID.randomUUID();
        return new GatewayChargeResult.PendingAction(GatewayType.MALGA, txId, "00020126360014BR.GOV.BCB.PIX..." + txId);
    }
}
