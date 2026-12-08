package com.alun.paymenthub.infrastructure.adapter.out.gateway;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.gateway.GatewayChargeResult;
import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class StartSeLegacyGatewayAdapter implements PaymentGatewayPort {

    @Override
    public boolean supports(GatewayType gateway, PaymentMethod method) {
        return gateway == GatewayType.STARTSE_LEGACY
                && (method == PaymentMethod.CREDIT_CARD || method == PaymentMethod.PIX);
    }

    @Override
    public GatewayChargeResult charge(GatewayChargeCommand command) {
        String txId = "startse_legacy_" + UUID.randomUUID();
        if (command.paymentMethod() == PaymentMethod.PIX) {
            return new GatewayChargeResult.PendingAction(
                    GatewayType.STARTSE_LEGACY,
                    txId,
                    "00020126360014BR.GOV.BCB.PIX.STARTSE..." + txId
            );
        }
        return new GatewayChargeResult.Approved(GatewayType.STARTSE_LEGACY, txId);
    }
}
