package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.application.port.out.OutboxPublisherPort;
import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.model.HmacSignatureVerifier;
import com.alun.paymenthub.domain.model.OutboxEvent;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentStatus;
import com.alun.paymenthub.domain.model.Tenant;
import com.alun.paymenthub.infrastructure.adapter.out.outbox.OutboxRelayWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class WebhookAndOutboxIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepositoryPort paymentRepository;

    @Autowired
    private OutboxRelayWorker outboxRelayWorker;

    @MockitoSpyBean
    private OutboxPublisherPort outboxPublisher;

    @Value("${webhook.hmac-secret}")
    private String hmacSecret;

    @Test
    void shouldRejectWebhookWithInvalidHmacSignature() throws Exception {
        String body = """
                {
                  "gateway": "MALGA",
                  "externalEventId": "evt-invalid-sig",
                  "externalTransactionId": "malga_pix_none",
                  "status": "APPROVED"
                }
                """;

        mockMvc.perform(post("/api/v1/webhooks/payments")
                        .header("X-Webhook-Signature", "invalid-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldProcessWebhookIdempotentlyBlockInvalidTransitionsAndRelayOutbox() throws Exception {
        String idempotencyKey = "pix-idem-" + UUID.randomUUID();
        String createPaymentPayload = """
                {
                  "paymentMethod": "PIX",
                  "basePrice": 1464.00,
                  "couponDiscount": 292.80,
                  "installments": 1
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/payments")
                        .header("X-Tenant-Id", "ALURA")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPaymentPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_ACTION"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String externalTxId = createdJson.get("externalTransactionId").asText();

        String approveEventId = "evt-approve-" + UUID.randomUUID();
        String approveWebhook = """
                {
                  "gateway": "MALGA",
                  "externalEventId": "%s",
                  "externalTransactionId": "%s",
                  "status": "APPROVED"
                }
                """.formatted(approveEventId, externalTxId);

        mockMvc.perform(post("/api/v1/webhooks/payments")
                        .header("X-Webhook-Signature", HmacSignatureVerifier.sign(hmacSecret, approveWebhook))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(approveWebhook))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.currentStatus").value("APPROVED"));

        // Duplicate webhook must be idempotent
        mockMvc.perform(post("/api/v1/webhooks/payments")
                        .header("X-Webhook-Signature", HmacSignatureVerifier.sign(hmacSecret, approveWebhook))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(approveWebhook))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));

        // Relay outbox via FOR UPDATE SKIP LOCKED
        int relayed = outboxRelayWorker.relayPendingEvents();
        assertEquals(1, relayed);
        verify(outboxPublisher, atLeastOnce()).publish(any(OutboxEvent.class));

        // Refund APPROVED payment -> REFUNDED
        String refundWebhook = """
                {
                  "gateway": "MALGA",
                  "externalEventId": "evt-refund-%s",
                  "externalTransactionId": "%s",
                  "status": "REFUNDED",
                  "reason": "7-day guarantee"
                }
                """.formatted(UUID.randomUUID(), externalTxId);

        mockMvc.perform(post("/api/v1/webhooks/payments")
                        .header("X-Webhook-Signature", HmacSignatureVerifier.sign(hmacSecret, refundWebhook))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refundWebhook))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStatus").value("REFUNDED"));

        // Invalid transition: REFUNDED -> APPROVED must return 422
        String lateApproveWebhook = """
                {
                  "gateway": "MALGA",
                  "externalEventId": "evt-late-approve-%s",
                  "externalTransactionId": "%s",
                  "status": "APPROVED"
                }
                """.formatted(UUID.randomUUID(), externalTxId);

        mockMvc.perform(post("/api/v1/webhooks/payments")
                        .header("X-Webhook-Signature", HmacSignatureVerifier.sign(hmacSecret, lateApproveWebhook))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lateApproveWebhook))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));

        Payment reloaded = paymentRepository.findByTenantAndIdempotencyKey(Tenant.ALURA, idempotencyKey).orElseThrow();
        assertEquals(PaymentStatus.REFUNDED, reloaded.status());
    }
}
