package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.application.service.QuoteCheckoutUseCase;
import com.alun.paymenthub.application.service.QuoteCheckoutUseCase.QuoteResult;
import com.alun.paymenthub.domain.model.Tenant;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/checkout")
public class CheckoutController {

    private final QuoteCheckoutUseCase quoteCheckoutUseCase;

    public CheckoutController(QuoteCheckoutUseCase quoteCheckoutUseCase) {
        this.quoteCheckoutUseCase = quoteCheckoutUseCase;
    }

    @PostMapping("/quote")
    public ResponseEntity<QuoteResult> quote(
            @RequestHeader("X-Tenant-Id") Tenant tenant,
            @Valid @RequestBody QuoteRequest request
    ) {
        BigDecimal coupon = request.couponDiscount() != null ? request.couponDiscount() : BigDecimal.ZERO;
        QuoteResult result = quoteCheckoutUseCase.quote(
                tenant,
                request.paymentMethod(),
                request.basePrice(),
                coupon,
                request.installments()
        );
        return ResponseEntity.ok(result);
    }
}
