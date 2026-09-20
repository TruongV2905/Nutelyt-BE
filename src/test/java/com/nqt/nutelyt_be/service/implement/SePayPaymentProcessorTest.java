package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.model.request.SePayWebhookRequest;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.security.SePaySignatureVerifierTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SePayPaymentProcessorTest {
    private final PaymentTransactionRepository payments = mock(PaymentTransactionRepository.class);
    private final MembershipOrderRepository orders = mock(MembershipOrderRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final UserSubscriptionRepository subscriptions = mock(UserSubscriptionRepository.class);
    private final SePayProperties properties = SePaySignatureVerifierTest.configuredProperties();
    private final Instant now = Instant.parse("2026-01-31T03:00:00Z");
    private final String code = "MEM0123456789ABCDEF0123";
    private final User user = User.builder().id(UUID.randomUUID()).status(UserStatus.ACTIVE).build();
    private final MembershipOrder order = MembershipOrder.builder().id(UUID.randomUUID()).user(user)
            .orderCode(code).planCode(MembershipPlanCode.PREMIUM_MONTHLY).amount(59000L)
            .status(MembershipOrderStatus.PENDING).createdAt(now.minusSeconds(60)).expiresAt(now.plusSeconds(600)).build();
    private final SePayPaymentProcessor processor = new SePayPaymentProcessor(payments, orders, users,
            subscriptions, properties, Clock.fixed(now, ZoneOffset.UTC));

    @BeforeEach
    void setup() {
        when(orders.findOwnerId(code)).thenReturn(Optional.of(user.getId()));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(orders.findByOrderCodeForUpdate(code)).thenReturn(Optional.of(order));
    }

    private SePayWebhookRequest request(String paymentCode, String content, String type, String account, long amount) {
        return new SePayWebhookRequest(123L, "MBBank", "2026-01-31 10:00:00", account, null,
                paymentCode, content, type, BigDecimal.valueOf(amount), "test-reference");
    }

    private SePayWebhookRequest valid() { return request(code, null, "in", "test-account", 59000L); }

    private PaymentTransaction saved() {
        var captor = ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(payments).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void activatesOnceUsingCalendarMonthAndMinimizesPersonalData() {
        processor.process(valid(), now);
        assertEquals(MembershipOrderStatus.PAID, order.getStatus());
        assertEquals(PaymentTransactionStatus.SUCCESS, saved().getStatus());
        assertNull(saved().getRawPayload());
        assertNull(saved().getContent());
        var captor = ArgumentCaptor.forClass(UserSubscription.class);
        verify(subscriptions).save(captor.capture());
        assertEquals(Instant.parse("2026-02-28T03:00:00Z"), captor.getValue().getExpiresAt());
        var sequence = inOrder(payments, users, orders, subscriptions);
        sequence.verify(payments).saveAndFlush(any());
        sequence.verify(users).findByIdForUpdate(user.getId());
        sequence.verify(orders).findByOrderCodeForUpdate(code);
        sequence.verify(subscriptions).findActive(user.getId(), now);
        sequence.verify(subscriptions).save(any());
    }

    @Test
    void duplicateIdDoesNotWriteOrActivate() {
        when(payments.existsBySepayTransactionId(123L)).thenReturn(true);
        processor.process(valid(), now);
        verify(payments, never()).saveAndFlush(any());
        verifyNoInteractions(orders, users, subscriptions);
    }

    @Test
    void wrongAmountLeavesPendingAndRecordsLedger() {
        processor.process(request(code, null, "in", "test-account", 1), now);
        assertEquals(PaymentTransactionStatus.INVALID_AMOUNT, saved().getStatus());
        assertEquals(MembershipOrderStatus.PENDING, order.getStatus());
        verify(subscriptions, never()).save(any());
    }

    @Test
    void wrongAccountAndOutgoingTransfersAreRejected() {
        processor.process(request(code, null, "out", "other-account", 59000), now);
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        verifyNoInteractions(orders, users, subscriptions);
    }

    @Test
    void wrongGatewayIsRejected() {
        properties.setBankGateway("OtherBank");
        processor.process(valid(), now);
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        verifyNoInteractions(subscriptions);
    }

    @Test
    void wrongSubAccountIsRejected() {
        properties.setBankSubAccount("different-sub-account");
        processor.process(valid(), now);
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        verifyNoInteractions(subscriptions);
    }

    @Test
    void missingOrderIsRecorded() {
        when(orders.findOwnerId(code)).thenReturn(Optional.empty());
        processor.process(valid(), now);
        assertEquals(PaymentTransactionStatus.ORDER_NOT_FOUND, saved().getStatus());
        assertNull(saved().getOrder());
    }

    @Test
    void fallsBackToSingleCompleteCodeInContent() {
        processor.process(request(null, "Chuyen tien " + code + " thanh toan", "in", "test-account", 59000), now);
        assertEquals(PaymentTransactionStatus.SUCCESS, saved().getStatus());
    }

    @Test
    void refusesAmbiguousCodes() {
        processor.process(request(null, code + " " + code, "in", "test-account", 59000), now);
        assertEquals(PaymentTransactionStatus.ORDER_NOT_FOUND, saved().getStatus());
    }

    @Test
    void expiryBoundaryDoesNotActivateEvenWhenBankTransferWasEarlier() {
        order.setExpiresAt(now);
        processor.process(valid(), now.minusSeconds(10));
        assertEquals(MembershipOrderStatus.EXPIRED, order.getStatus());
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        verify(subscriptions, never()).save(any());
    }

    @Test
    void previouslyPaidOrderDoesNotActivateAgain() {
        order.setStatus(MembershipOrderStatus.PAID);
        processor.process(valid(), now);
        assertEquals(PaymentTransactionStatus.ORDER_ALREADY_PAID, saved().getStatus());
        verifyNoInteractions(subscriptions);
    }

    @Test
    void activeSubscriptionFromAnotherOrderBlocksActivation() {
        when(subscriptions.findActive(user.getId(), now)).thenReturn(Optional.of(UserSubscription.builder().build()));
        processor.process(valid(), now);
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        assertEquals(MembershipOrderStatus.PENDING, order.getStatus());
        verify(subscriptions, never()).save(any());
    }

    @Test
    void transferBeforeOrderIsRejected() {
        processor.process(valid(), now.minusSeconds(120));
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        verify(subscriptions, never()).save(any());
    }

    @Test
    void cancelledOrderIsRejected() {
        order.setStatus(MembershipOrderStatus.CANCELLED);
        processor.process(valid(), now);
        assertEquals(PaymentTransactionStatus.REJECTED, saved().getStatus());
        verify(subscriptions, never()).save(any());
    }
}
