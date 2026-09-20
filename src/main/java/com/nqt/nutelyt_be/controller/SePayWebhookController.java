package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.service.interfaces.ISePayWebhook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments/sepay")
@Tag(name = "SePay", description = "Bank transfer notifications authenticated by SePay HMAC")
@RequiredArgsConstructor
public class SePayWebhookController {
    private final ISePayWebhook service;

    @PostMapping(
            value = "/webhook",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Map<String, Boolean>> webhook(
            @RequestBody byte[] rawBody,

            @RequestHeader(
                    value = "X-SePay-Signature",
                    required = false
            )
            String signature,

            @RequestHeader(
                    value = "X-SePay-Timestamp",
                    required = false
            )
            String timestamp
    ) {

        service.handle(
                rawBody,
                signature,
                timestamp
        );

        return ResponseEntity.ok(
                Map.of("success", true)
        );
    }
}
