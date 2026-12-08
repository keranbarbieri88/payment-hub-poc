package com.alun.paymenthub.infrastructure.adapter.in.web;

import com.alun.paymenthub.application.service.QuoteCheckoutUseCase;
import com.alun.paymenthub.application.service.QuoteCheckoutUseCase.QuoteResult;
import com.alun.paymenthub.domain.exception.DomainException;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.Installment;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.PriceQuote;
import com.alun.paymenthub.domain.model.Tenant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CheckoutController.class)
class CheckoutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QuoteCheckoutUseCase quoteCheckoutUseCase;

    @Test
    void shouldReturn200WithQuoteWhenRequestIsValid() throws Exception {
        PriceQuote quote = new PriceQuote(
                Tenant.ALURA,
                PaymentMethod.PIX,
                GatewayType.MALGA,
                new BigDecimal("1464.00"),
                new BigDecimal("292.80"),
                new BigDecimal("58.56"),
                new BigDecimal("1112.64"),
                List.of(new Installment(1, new BigDecimal("1112.64")))
        );
        when(quoteCheckoutUseCase.quote(
                Tenant.ALURA,
                PaymentMethod.PIX,
                new BigDecimal("1464.00"),
                new BigDecimal("292.80"),
                1
        )).thenReturn(new QuoteResult(quote, "MalgaPixGatewayAdapter"));

        String payload = """
                {
                  "paymentMethod": "PIX",
                  "basePrice": 1464.00,
                  "couponDiscount": 292.80,
                  "installments": 1
                }
                """;

        mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("X-Tenant-Id", "ALURA")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quote.tenant").value("ALURA"))
                .andExpect(jsonPath("$.quote.routedGateway").value("MALGA"))
                .andExpect(jsonPath("$.quote.total").value(1112.64))
                .andExpect(jsonPath("$.adapterName").value("MalgaPixGatewayAdapter"));
    }

    @Test
    void shouldReturn422WhenDomainExceptionIsThrown() throws Exception {
        when(quoteCheckoutUseCase.quote(
                Tenant.LUMINA,
                PaymentMethod.PIX,
                new BigDecimal("1188.00"),
                BigDecimal.ZERO,
                1
        )).thenThrow(new DomainException("Payment method PIX is not allowed for tenant LUMINA"));

        String payload = """
                {
                  "paymentMethod": "PIX",
                  "basePrice": 1188.00,
                  "installments": 1
                }
                """;

        mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("X-Tenant-Id", "LUMINA")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("Business Rule Violation"))
                .andExpect(jsonPath("$.message").value("Payment method PIX is not allowed for tenant LUMINA"));
    }

    @Test
    void shouldReturn400WhenPayloadValidationFails() throws Exception {
        String invalidPayload = """
                {
                  "paymentMethod": "CREDIT_CARD",
                  "basePrice": 0,
                  "installments": 0
                }
                """;

        mockMvc.perform(post("/api/v1/checkout/quote")
                        .header("X-Tenant-Id", "ALURA")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Validation Error"));
    }
}
