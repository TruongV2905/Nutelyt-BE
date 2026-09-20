package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.IMembershipOrder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/membership")
@SecurityRequirement(name = "api")
@Tag(name = "Membership", description = "Purchase membership and view your own payments")
@RequiredArgsConstructor
public class MembershipOrderController {
    private final IMembershipOrder service;

    @PostMapping("/orders")
    @Operation(summary = "Create a membership order", description = "Creates a QR payment with server pricing. Requires JWT and no active Premium subscription")
    public ResponseEntity<APIResponse<MembershipOrderResponse>> create(Principal principal, @Valid @RequestBody MembershipOrderRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "Membership order created",
                service.create(UUID.fromString(principal.getName()), request), true));
    }

    @GetMapping("/orders/{orderCode}")
    @Operation(summary = "Get my payment status", description = "Returns only the authenticated user's order and payment instructions while pending")
    public ResponseEntity<APIResponse<MembershipOrderResponse>> get(Principal principal,
            @Parameter(description = "Membership order code", required = true) @PathVariable String orderCode) {
        return ResponseEntity.ok(APIResponse.response(200, "Membership order",
                service.get(UUID.fromString(principal.getName()), orderCode), true));
    }

    @GetMapping("/orders/{orderCode}/receipt")
    @Operation(summary = "Get my payment receipt", description = "Returns a receipt for the authenticated user's paid order")
    public ResponseEntity<APIResponse<PaymentReceiptResponse>> receipt(Principal principal,
            @Parameter(description = "Paid membership order code", required = true) @PathVariable String orderCode) {
        return ResponseEntity.ok(APIResponse.response(200, "Payment receipt",
                service.receipt(UUID.fromString(principal.getName()), orderCode), true));
    }

    @GetMapping("/me")
    @Operation(summary = "Get my membership", description = "Returns the current plan and AI daily limit; expired subscriptions fall back to BASIC")
    public ResponseEntity<APIResponse<MembershipStatusResponse>> current(Principal principal) {
        return ResponseEntity.ok(APIResponse.response(200, "Current membership",
                service.current(UUID.fromString(principal.getName())), true));
    }

    @GetMapping("/history")
    @Operation(summary = "Get my payment history", description = "Returns the authenticated user's orders, including unsuccessful orders; maximum page size 100")
    public ResponseEntity<APIResponse<PageResponse<MembershipOrderResponse>>> history(Principal principal,
            @ParameterObject @ModelAttribute PageRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "Membership history",
                service.history(UUID.fromString(principal.getName()), request), true));
    }
}
