package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.MembershipOrderRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.request.RevenueRequest;
import com.nqt.nutelyt_be.model.response.*;
import java.util.UUID;

public interface IMembershipOrder {
    RevenueResponse revenue(RevenueRequest request);
    MembershipOrderResponse create(UUID userId, MembershipOrderRequest request);
    MembershipOrderResponse get(UUID userId, String code);
    PaymentReceiptResponse receipt(UUID userId, String code);
    MembershipStatusResponse current(UUID userId);
    PageResponse<MembershipOrderResponse> history(UUID userId, PageRequest request);
}
