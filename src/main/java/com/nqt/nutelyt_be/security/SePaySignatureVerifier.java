package com.nqt.nutelyt_be.security;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;

@Component
@RequiredArgsConstructor
public class SePaySignatureVerifier {
    private final SePayProperties properties;
    private final Clock clock;

    public void verify(byte[] body, String signature, String timestamp) {
        properties.requireConfigured();
        if (signature == null || signature.isBlank() || timestamp == null || timestamp.isBlank()) {
            throw new GlobalException(ErrorCode.UNAUTHENTICATED,
                    "Missing SePay HMAC headers: configure HMAC-SHA256 authentication on the SePay webhook");
        }
        if (signature == null || !signature.matches("sha256=[0-9a-fA-F]{64}")
                || timestamp == null || !timestamp.matches("[0-9]{1,12}")) {
            throw new GlobalException(ErrorCode.UNAUTHENTICATED, "Invalid SePay HMAC header format");
        }
        long signedAt = Long.parseLong(timestamp);
        long now = clock.instant().getEpochSecond();
        if (signedAt < now - properties.getTimestampToleranceSeconds()
                || signedAt > now + properties.getTimestampToleranceSeconds()) {
            throw new GlobalException(ErrorCode.UNAUTHENTICATED, "SePay webhook timestamp is outside the allowed time window");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.getWebhookSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            if (!MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(signature.substring(7)))) {
                throw new GlobalException(ErrorCode.UNAUTHENTICATED, "Invalid SePay webhook signature");
            }
        } catch (GeneralSecurityException ex) {
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }
}
