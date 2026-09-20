package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.MembershipPlanCode;
import java.time.Instant;

public record PaymentReceiptResponse(String orderCode, MembershipPlanCode planCode, Long amount,
                                     String currency, String gateway, String referenceCode,
                                     Long sepayTransactionId, Instant paidAt) { }
