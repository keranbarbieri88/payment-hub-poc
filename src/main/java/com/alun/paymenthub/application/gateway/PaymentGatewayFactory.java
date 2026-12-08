package com.alun.paymenthub.application.gateway;

import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.domain.exception.DomainException;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Resolves the concrete PaymentGatewayPort adapter for a routed (GatewayType, PaymentMethod) pair.
 */
@Component
public class PaymentGatewayFactory {

    private final List<PaymentGatewayPort> gateways;

    public PaymentGatewayFactory(List<PaymentGatewayPort> gateways) {
        this.gateways = List.copyOf(gateways);
    }

    public PaymentGatewayPort resolve(GatewayType gateway, PaymentMethod method) {
        return gateways.stream()
                .filter(adapter -> adapter.supports(gateway, method))
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "No gateway adapter registered for gateway=%s and method=%s".formatted(gateway, method)));
    }
}
