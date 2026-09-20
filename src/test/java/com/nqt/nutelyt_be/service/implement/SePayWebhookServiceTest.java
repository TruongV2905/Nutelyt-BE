package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.repository.PaymentTransactionRepository;
import com.nqt.nutelyt_be.security.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SePayWebhookServiceTest {
    private final Instant now = Instant.parse("2026-09-20T03:00:00Z");
    private final SePayProperties properties = SePaySignatureVerifierTest.configuredProperties();
    private final SePayPaymentProcessor processor = mock(SePayPaymentProcessor.class);
    private final PaymentTransactionRepository payments = mock(PaymentTransactionRepository.class);
    private final String body = """
            {"id":123,"gateway":"MBBank","transactionDate":"2026-09-20 10:00:00",
             "accountNumber":"test-account","transferType":"in","transferAmount":59000,
             "accumulated":1000000,"description":"private sender data"}
            """;

    private void handle(String json) throws Exception {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new SePayWebhookService(new SePaySignatureVerifier(properties, Clock.fixed(now, ZoneOffset.UTC)),
                    JsonMapper.builder().build(), factory.getValidator(), processor, payments);
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            String timestamp = Long.toString(now.getEpochSecond());
            service.handle(bytes, SePaySignatureVerifierTest.sign(bytes, timestamp, properties.getWebhookSecret()), timestamp);
        }
    }

    @Test
    void parsesDocumentedPayloadAndVietnamTimezone() throws Exception {
        handle(body);
        verify(processor).process(argThat(r -> r.id() == 123L && r.transferAmount().longValueExact() == 59000), eq(now));
    }

    @Test
    void rejectsFractionalVndNullAndInvalidDate() {
        assertThrows(GlobalException.class, () -> handle(body.replace("59000", "59000.5")));
        assertThrows(GlobalException.class, () -> handle(body.replace("123", "123.5")));
        assertThrows(GlobalException.class, () -> handle("null"));
        assertThrows(GlobalException.class, () -> handle(body.replace("2026-09-20", "2026-02-30")));
        verifyNoInteractions(processor);
    }

    @Test
    void acknowledgesConcurrentDuplicateOnlyAfterProcessorRolledBack() throws Exception {
        doThrow(new DataIntegrityViolationException("duplicate")).when(processor).process(any(), any());
        when(payments.existsBySepayTransactionId(123L)).thenReturn(true);
        assertDoesNotThrow(() -> handle(body));
    }

    @Test
    void doesNotSwallowUnrelatedDatabaseFailure() {
        doThrow(new DataIntegrityViolationException("unrelated")).when(processor).process(any(), any());
        assertThrows(DataIntegrityViolationException.class, () -> handle(body));
    }
}
