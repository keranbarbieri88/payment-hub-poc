package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.application.service.ProcessWebhookUseCase;
import com.alun.paymenthub.application.service.ProcessWebhookUseCase.WebhookResult;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final ProcessWebhookUseCase processWebhookUseCase;

    public WebhookController(ProcessWebhookUseCase processWebhookUseCase) {
        this.processWebhookUseCase = processWebhookUseCase;
    }

    @PostMapping("/payments")
    public ResponseEntity<WebhookResult> handlePaymentWebhook(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestBody String rawPayload
    ) {
        return ResponseEntity.ok(processWebhookUseCase.process(signature, rawPayload));
    }
}
