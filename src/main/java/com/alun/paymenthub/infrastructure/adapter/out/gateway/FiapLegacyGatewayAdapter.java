package com.alun.paymenthub.infrastructure.adapter.out.gateway;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.gateway.GatewayChargeResult;
import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class FiapLegacyGatewayAdapter implements PaymentGatewayPort {

    @Override
    public boolean supports(GatewayType gateway, PaymentMethod method) {
        return gateway == GatewayType.FIAP_LEGACY
                && (method == PaymentMethod.CREDIT_CARD || method == PaymentMethod.PIX);
    }

    @Override
    public GatewayChargeResult charge(GatewayChargeCommand command) {
        String txId = "fiap_legacy_" + UUID.randomUUID();
        if (command.paymentMethod() == PaymentMethod.PIX) {
            return new GatewayChargeResult.PendingAction(
                    GatewayType.FIAP_LEGACY,
                    txId,
                    "00020126360014BR.GOV.BCB.PIX.FIAP..." + txId
            );
        }
        return new GatewayChargeResult.Approved(GatewayType.FIAP_LEGACY, txId);
    }
}
