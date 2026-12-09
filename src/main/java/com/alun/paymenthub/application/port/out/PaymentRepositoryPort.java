package com.alun.paymenthub.application.port.out;

import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.Tenant;

import java.util.Optional;

/**
 * Essential output port #2: abstracts persistence for payment transactions.
 */
public interface PaymentRepositoryPort {

    Optional<Payment> findByTenantAndIdempotencyKey(Tenant tenant, String idempotencyKey);

    Payment save(Payment payment);
}
