package com.alun.paymenthub.application.service;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.gateway.GatewayChargeResult;
import com.alun.paymenthub.application.gateway.PaymentGatewayFactory;
import com.alun.paymenthub.application.port.out.PaymentGatewayPort;
import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.exception.DomainException;
import com.alun.paymenthub.domain.exception.IdempotencyConflictException;
import com.alun.paymenthub.domain.model.OutboxEvent;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.PaymentStatus;
import com.alun.paymenthub.domain.model.PriceQuote;
import com.alun.paymenthub.domain.model.PricingCalculator;
import com.alun.paymenthub.domain.model.RequestHasher;
import com.alun.paymenthub.domain.model.Tenant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Direct UseCase for idempotent payment execution.
 * Persists PROCESSING before calling the external gateway and never holds a DB transaction during HTTP calls.
 */
@Service
public class ProcessPaymentUseCase {

    private final PaymentRepositoryPort paymentRepository;
    private final PaymentGatewayFactory gatewayFactory;

    public ProcessPaymentUseCase(
            PaymentRepositoryPort paymentRepository,
            PaymentGatewayFactory gatewayFactory
    ) {
        this.paymentRepository = paymentRepository;
        this.gatewayFactory = gatewayFactory;
    }

    public ProcessPaymentResult execute(
            Tenant tenant,
            String idempotencyKey,
            PaymentMethod method,
            BigDecimal basePrice,
            BigDecimal couponDiscount,
            int installments
    ) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new DomainException("Idempotency-Key header is required");
        }
        String normalizedKey = idempotencyKey.trim();
        String requestHash = RequestHasher.sha256(tenant, method, basePrice, couponDiscount, installments);
        
        Optional<Payment> existing = paymentRepository.findByTenantAndIdempotencyKey(tenant, normalizedKey);
        if (existing.isPresent()) {
            return new ProcessPaymentResult(resolveExisting(existing.get(), requestHash), true);
        }
        
        PriceQuote quote = PricingCalculator.calculate(tenant, method, basePrice, couponDiscount, installments);
        
        Payment processingPayment;
        try {
            processingPayment = paymentRepository.save(
                    Payment.startProcessing(quote, normalizedKey, requestHash, installments)
            );
        } catch (DataIntegrityViolationException race) {
            Payment concurrent = paymentRepository.findByTenantAndIdempotencyKey(tenant, normalizedKey)
                    .orElseThrow(() -> race);
            return new ProcessPaymentResult(resolveExisting(concurrent, requestHash), true);
        }

        PaymentGatewayPort gateway = gatewayFactory.resolve(quote.routedGateway(), method);
        GatewayChargeResult result = gateway.charge(new GatewayChargeCommand(
                tenant,
                method,
                quote.total(),
                installments,
                normalizedKey
        ));

        OutboxEvent outboxEvent = null;
        switch (result) {
            case GatewayChargeResult.Approved approved -> {
                processingPayment.markApproved(approved.externalTransactionId());
                String payload = "{\"paymentId\":\"%s\",\"tenant\":\"%s\",\"amount\":%s,\"gateway\":\"%s\"}"
                        .formatted(processingPayment.id(), tenant, quote.total().toPlainString(), quote.routedGateway());
                outboxEvent = OutboxEvent.pending(processingPayment.id(), tenant, "PAYMENT_APPROVED", payload);
            }
            case GatewayChargeResult.PendingAction pending ->
                    processingPayment.markPendingAction(pending.externalTransactionId(), pending.qrCodeOrRedirectUrl());
            case GatewayChargeResult.Declined declined ->
                    processingPayment.markFailed(declined.reason());
        }

        Payment saved = paymentRepository.saveWithOutbox(processingPayment, outboxEvent);
        return new ProcessPaymentResult(saved, false);
    }

    private Payment resolveExisting(Payment existing, String requestHash) {
        if (!existing.requestHash().equals(requestHash)) {
            throw new DomainException("Idempotency-Key already used with a different request payload");
        }
        if (existing.status() == PaymentStatus.PROCESSING) {
            throw new IdempotencyConflictException("Payment request with this Idempotency-Key is still processing");
        }
        return existing;
    }

    public record ProcessPaymentResult(Payment payment, boolean replayed) {
    }
}
