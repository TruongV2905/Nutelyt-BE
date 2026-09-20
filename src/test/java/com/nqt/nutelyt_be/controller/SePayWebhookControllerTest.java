package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.exception.GlobalExceptionHandler;
import com.nqt.nutelyt_be.repository.PaymentTransactionRepository;
import com.nqt.nutelyt_be.security.*;
import com.nqt.nutelyt_be.service.implement.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SePayWebhookControllerTest {
    @Test
    void rawBodyHmacAndAcknowledgementWorkThroughHttpBinding() throws Exception {
        Instant now = Instant.parse("2026-09-20T03:00:00Z");
        SePayProperties properties = SePaySignatureVerifierTest.configuredProperties();
        var processor = mock(SePayPaymentProcessor.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new SePayWebhookService(new SePaySignatureVerifier(properties, Clock.fixed(now, ZoneOffset.UTC)),
                    JsonMapper.builder().build(), factory.getValidator(), processor, mock(PaymentTransactionRepository.class));
            var mvc = MockMvcBuilders.standaloneSetup(new SePayWebhookController(service))
                    .setControllerAdvice(new GlobalExceptionHandler()).build();
            byte[] body = """
                    { "id":123, "gateway":"MBBank", "transactionDate":"2026-09-20 10:00:00",
                      "accountNumber":"test-account", "transferType":"in", "transferAmount":59000,
                      "content":"thanh toán" }
                    """.getBytes(StandardCharsets.UTF_8);
            String timestamp = Long.toString(now.getEpochSecond());
            String signature = SePaySignatureVerifierTest.sign(body, timestamp, properties.getWebhookSecret());
            mvc.perform(post("/api/payments/sepay/webhook").contentType("application/json").content(body)
                            .header("X-SePay-Signature", signature).header("X-SePay-Timestamp", timestamp))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
            verify(processor).process(any(), eq(now));
            clearInvocations(processor);
            mvc.perform(post("/api/payments/sepay/webhook").contentType("application/json").content(body))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value(
                            "Missing SePay HMAC headers: configure HMAC-SHA256 authentication on the SePay webhook"));
            verifyNoInteractions(processor);
        }
    }
}
