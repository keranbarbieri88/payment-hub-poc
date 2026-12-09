package com.alun.paymenthub.application.port.out;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.gateway.GatewayChargeResult;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;

/**
 * Essential output port #1: abstracts external payment acquirers/orchestrators.
 * Dependency Inversion:
 *  Before: Domain -> depends on -> Malga
 *  After: Domain -> define PaymentGatewayPort <- MalgaAdapter
 */
public interface PaymentGatewayPort {

    boolean supports(GatewayType gateway, PaymentMethod method);

    GatewayChargeResult charge(GatewayChargeCommand command);
}
