package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.MembershipOrderMapper;
import com.nqt.nutelyt_be.model.request.MembershipOrderRequest;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.security.SePaySignatureVerifierTest;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MembershipOrderServiceTest {
    private final MembershipOrderRepository orders = mock(MembershipOrderRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final UserSubscriptionRepository subscriptions = mock(UserSubscriptionRepository.class);
    private final PaymentTransactionRepository payments = mock(PaymentTransactionRepository.class);
    private final SePayProperties properties = SePaySignatureVerifierTest.configuredProperties();
    private final UUID userId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-09-20T03:00:00Z");
    private final MembershipOrderService service = new MembershipOrderService(orders, users, subscriptions,
            payments, Mappers.getMapper(MembershipOrderMapper.class), new SePayPaymentGateway(properties),
            properties, Clock.fixed(now, ZoneOffset.UTC));

    private void user() {
        User user = User.builder().id(userId).status(UserStatus.ACTIVE).build();
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(users.findById(userId)).thenReturn(Optional.of(user));
    }

    @Test
    void createsYearlyOrderWithServerPriceAndEncodedQr() {
        user();
        when(orders.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var response = service.create(userId, new MembershipOrderRequest(MembershipPlanCode.PREMIUM_YEARLY));
        assertEquals(590000L, response.amount());
        assertEquals(now.plusSeconds(900), response.expiresAt());
        assertTrue(response.orderCode().matches("MEM[A-F0-9]{20}"));
        assertTrue(response.paymentInstruction().qrUrl().contains("amount=590000"));
        assertTrue(response.paymentInstruction().qrUrl().contains("des=" + response.orderCode()));
        assertFalse(response.paymentInstruction().qrUrl().contains(properties.getWebhookSecret()));
    }

    @Test
    void rejectsBasicAndExistingPremium() {
        assertThrows(GlobalException.class, () -> service.create(userId, new MembershipOrderRequest(MembershipPlanCode.BASIC)));
        user();
        when(subscriptions.findActive(userId, now)).thenReturn(Optional.of(UserSubscription.builder().build()));
        GlobalException ex = assertThrows(GlobalException.class,
                () -> service.create(userId, new MembershipOrderRequest(MembershipPlanCode.PREMIUM_MONTHLY)));
        assertEquals(ErrorCode.ACTIVE_SUBSCRIPTION_EXISTS, ex.getErrorCode());
        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void cannotReadAnotherUsersOrderOrReceipt() {
        user();
        assertThrows(GlobalException.class, () -> service.get(userId, "other-users-order"));
        assertThrows(GlobalException.class, () -> service.receipt(userId, "other-users-order"));
        verifyNoInteractions(payments);
    }

    @Test
    void expiredOrderHasNoPaymentInstructionsBeforeSchedulerRuns() {
        user();
        when(orders.findByOrderCodeAndUserId("expired", userId)).thenReturn(Optional.of(MembershipOrder.builder()
                .orderCode("expired").status(MembershipOrderStatus.PENDING).expiresAt(now).build()));
        var response = service.get(userId, "expired");
        assertEquals(MembershipOrderStatus.EXPIRED, response.status());
        assertNull(response.paymentInstruction());
    }

    @Test
    void fallsBackToBasicWithoutActiveSubscription() {
        user();
        var response = service.current(userId);
        assertEquals(MembershipPlanCode.BASIC, response.planCode());
        assertEquals(5, response.dailyAiLimit());
    }

    @Test
    void receiptRequiresPaidOrder() {
        user();
        when(orders.findByOrderCodeAndUserId("pending", userId)).thenReturn(Optional.of(MembershipOrder.builder()
                .status(MembershipOrderStatus.PENDING).build()));
        assertThrows(GlobalException.class, () -> service.receipt(userId, "pending"));
        verifyNoInteractions(payments);
    }
}
