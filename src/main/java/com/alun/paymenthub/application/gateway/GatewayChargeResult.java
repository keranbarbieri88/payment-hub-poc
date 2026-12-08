package com.alun.paymenthub.application.gateway;

import com.alun.paymenthub.domain.model.GatewayType;

/**
 * Sealed result hierarchy for gateway charge responses, enabling exhaustive switch pattern matching.
 */
public sealed interface GatewayChargeResult
        permits GatewayChargeResult.Approved, GatewayChargeResult.PendingAction, GatewayChargeResult.Declined {

    GatewayType gateway();

    record Approved(GatewayType gateway, String externalTransactionId) implements GatewayChargeResult {
    }

    record PendingAction(GatewayType gateway, String externalTransactionId, String qrCodeOrRedirectUrl)
            implements GatewayChargeResult {
    }

    record Declined(GatewayType gateway, String reason) implements GatewayChargeResult {
    }
}
