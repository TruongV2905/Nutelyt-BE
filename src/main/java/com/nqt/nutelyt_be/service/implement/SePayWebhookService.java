package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.SePayWebhookRequest;
import com.nqt.nutelyt_be.repository.PaymentTransactionRepository;
import com.nqt.nutelyt_be.security.SePaySignatureVerifier;
import com.nqt.nutelyt_be.service.interfaces.ISePayWebhook;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.DeserializationFeature;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

@Service
@RequiredArgsConstructor
public class SePayWebhookService implements ISePayWebhook {
    private final SePaySignatureVerifier verifier;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final SePayPaymentProcessor processor;
    private final PaymentTransactionRepository payments;

    public void handle(byte[] rawBody, String signature, String timestamp) {
        verifier.verify(rawBody, signature, timestamp);
        SePayWebhookRequest request;
        java.time.Instant transactionAt;
        try {
            if (rawBody.length > 32_768) throw new IllegalArgumentException();
            request = objectMapper.readerFor(SePayWebhookRequest.class)
                    .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT).readValue(rawBody);
            if (request == null || !validator.validate(request).isEmpty()) throw new IllegalArgumentException();
            transactionAt = LocalDateTime.parse(request.transactionDate(),
                    DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT))
                    .atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
        } catch (RuntimeException ex) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "Invalid SePay webhook payload");
        }
        try {
            processor.process(request, transactionAt);
        } catch (DataIntegrityViolationException ex) {
            // Processor transaction has rolled back before checking the committed winner.
            if (!payments.existsBySepayTransactionId(request.id())) throw ex;
        }
    }
}
