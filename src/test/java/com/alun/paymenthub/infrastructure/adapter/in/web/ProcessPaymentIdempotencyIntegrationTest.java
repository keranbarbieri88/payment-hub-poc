package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.application.gateway.GatewayChargeCommand;
import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.PricingCalculator;
import com.alun.paymenthub.domain.model.RequestHasher;
import com.alun.paymenthub.domain.model.Tenant;
import com.alun.paymenthub.infrastructure.adapter.out.gateway.MalgaCreditCardGatewayAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ProcessPaymentIdempotencyIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PaymentRepositoryPort paymentRepository;

    @MockitoSpyBean
    private MalgaCreditCardGatewayAdapter malgaCreditCardGateway;

    @Test
    void shouldReturnSavedPaymentOnReplayWithoutCallingGatewayTwice() throws Exception {
        String idempotencyKey = "idem-replay-" + UUID.randomUUID();
        String payload = """
                {
                  "paymentMethod": "CREDIT_CARD",
                  "basePrice": 1188.00,
                  "installments": 12
                }
                """;

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-Tenant-Id", "lumina")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.replayed").value(false))
                .andExpect(jsonPath("$.routedGateway").value("MALGA"));

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-Tenant-Id", "LUMINA")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.replayed").value(true));

        verify(malgaCreditCardGateway, times(1)).charge(any(GatewayChargeCommand.class));
    }

    @Test
    void shouldReturn422WhenIdempotencyKeyIsReusedWithDifferentPayload() throws Exception {
        String idempotencyKey = "idem-mismatch-" + UUID.randomUUID();
        String firstPayload = """
                {
                  "paymentMethod": "CREDIT_CARD",
                  "basePrice": 1188.00,
                  "installments": 12
                }
                """;
        String differentPayload = """
                {
                  "paymentMethod": "CREDIT_CARD",
                  "basePrice": 1500.00,
                  "installments": 12
                }
                """;

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-Tenant-Id", "LUMINA")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstPayload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-Tenant-Id", "LUMINA")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(differentPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("Business Rule Violation"));
    }

    @Test
    void shouldReturn409ConflictWhenPaymentIsStillProcessing() throws Exception {
        String idempotencyKey = "idem-processing-" + UUID.randomUUID();
        var quote = PricingCalculator.calculate(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1464.00"),
                BigDecimal.ZERO,
                12
        );
        String hash = RequestHasher.sha256(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1464.00"),
                BigDecimal.ZERO,
                12
        );
        paymentRepository.save(Payment.startProcessing(quote, idempotencyKey, hash, 12));

        String payload = """
                {
                  "paymentMethod": "CREDIT_CARD",
                  "basePrice": 1464.00,
                  "installments": 12
                }
                """;

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-Tenant-Id", "ALURA")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Idempotency Conflict"));
    }
}
