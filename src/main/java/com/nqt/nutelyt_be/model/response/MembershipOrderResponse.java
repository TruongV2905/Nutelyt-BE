package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.*;
import java.time.Instant;

public record MembershipOrderResponse(String orderCode, MembershipPlanCode planCode, Long amount,
        String currency, MembershipOrderStatus status, Instant createdAt, Instant expiresAt,
        Instant paidAt, PaymentInstruction paymentInstruction) { }
