package com.nqt.nutelyt_be.security;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.exception.GlobalException;
import org.junit.jupiter.api.Test;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.HexFormat;
import static org.junit.jupiter.api.Assertions.*;

public class SePaySignatureVerifierTest {
    private final Instant now = Instant.parse("2026-09-20T03:00:00Z");
    private final SePayProperties properties = configuredProperties();
    private final SePaySignatureVerifier verifier = new SePaySignatureVerifier(properties, Clock.fixed(now, ZoneOffset.UTC));

    public static SePayProperties configuredProperties() {
        SePayProperties p = new SePayProperties();
        p.setEnabled(true);
        p.setWebhookSecret("test-only-hmac-secret");
        p.setBankAccountNumber("test-account");
        p.setBankAccountName("Test Account");
        p.setBankCode("MB");
        p.setBankGateway("MBBank");
        return p;
    }

    public static String sign(byte[] body, String timestamp, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
    }

    @Test
    void verifiesOriginalUtf8BytesAndRejectsChangedWhitespace() throws Exception {
        byte[] body = "{\"content\":\"thanh toán\"}".getBytes(StandardCharsets.UTF_8);
        String time = Long.toString(now.getEpochSecond());
        String signature = sign(body, time, properties.getWebhookSecret());
        assertDoesNotThrow(() -> verifier.verify(body, signature, time));
        assertThrows(GlobalException.class, () -> verifier.verify("{}".getBytes(StandardCharsets.UTF_8), signature, time));
    }

    @Test
    void rejectsStaleFutureMalformedAndMissingHeaders() throws Exception {
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        for (long offset : new long[]{-301, 301}) {
            String time = Long.toString(now.getEpochSecond() + offset);
            String signature = sign(body, time, properties.getWebhookSecret());
            assertThrows(GlobalException.class, () -> verifier.verify(body, signature, time));
        }
        assertThrows(GlobalException.class, () -> verifier.verify(body, null, null));
        assertThrows(GlobalException.class, () -> verifier.verify(body, "sha256=" + "0".repeat(64), "99999999999999999999999"));
    }

    @Test
    void failsClosedWhenDisabledOrSecretMissing() {
        properties.setEnabled(false);
        assertThrows(GlobalException.class, () -> verifier.verify(new byte[0], null, null));
        properties.setEnabled(true);
        properties.setWebhookSecret("");
        assertThrows(GlobalException.class, () -> verifier.verify(new byte[0], null, null));
    }
}
