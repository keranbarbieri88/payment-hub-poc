package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.application.service.ProcessPaymentUseCase;
import com.alun.paymenthub.application.service.ProcessPaymentUseCase.ProcessPaymentResult;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.PaymentStatus;
import com.alun.paymenthub.domain.model.Tenant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final ProcessPaymentUseCase processPaymentUseCase;

    public PaymentController(ProcessPaymentUseCase processPaymentUseCase) {
        this.processPaymentUseCase = processPaymentUseCase;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader("X-Tenant-Id") Tenant tenant,
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
            @Valid @RequestBody QuoteRequest request
    ) {
        BigDecimal coupon = request.couponDiscount() != null ? request.couponDiscount() : BigDecimal.ZERO;
        ProcessPaymentResult result = processPaymentUseCase.execute(
                tenant,
                idempotencyKey,
                request.paymentMethod(),
                request.basePrice(),
                coupon,
                request.installments()
        );
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(PaymentResponse.from(result));
    }

    public record PaymentResponse(
            UUID paymentId,
            Tenant tenant,
            String idempotencyKey,
            PaymentMethod paymentMethod,
            GatewayType routedGateway,
            PaymentStatus status,
            BigDecimal totalAmount,
            int installments,
            String externalTransactionId,
            String actionPayload,
            String failureReason,
            boolean replayed,
            Instant updatedAt
    ) {
        static PaymentResponse from(ProcessPaymentResult result) {
            Payment p = result.payment();
            return new PaymentResponse(
                    p.id(),
                    p.tenant(),
                    p.idempotencyKey(),
                    p.paymentMethod(),
                    p.routedGateway(),
                    p.status(),
                    p.totalAmount(),
                    p.installments(),
                    p.externalTransactionId(),
                    p.actionPayload(),
                    p.failureReason(),
                    result.replayed(),
                    p.updatedAt()
            );
        }
    }
}
