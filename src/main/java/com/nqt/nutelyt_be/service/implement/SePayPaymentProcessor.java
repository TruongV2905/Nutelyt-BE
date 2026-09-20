package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.model.request.SePayWebhookRequest;
import com.nqt.nutelyt_be.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class SePayPaymentProcessor {
    private static final Pattern ORDER_CODE = Pattern.compile("(?<![A-Z0-9])MEM[A-F0-9]{20}(?![A-Z0-9])");
    private final PaymentTransactionRepository payments;
    private final MembershipOrderRepository orders;
    private final UserRepository users;
    private final UserSubscriptionRepository subscriptions;
    private final SePayProperties properties;
    private final Clock clock;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void process(SePayWebhookRequest request, Instant transactionAt) {
        if (payments.existsBySepayTransactionId(request.id())) return;
        Instant now = clock.instant();
        String code = resolveCode(request);
        PaymentTransaction payment = PaymentTransaction.builder()
                .sepayTransactionId(request.id()).gateway(request.gateway()).referenceCode(request.referenceCode())
                .paymentCode(code).transferAmount(request.transferAmount().longValueExact())
                .transferType(request.transferType()).transactionAt(transactionAt)
                .createdAt(now).status(PaymentTransactionStatus.RECEIVED).build();
        // Claim the unique SePay ID before modifying any order or entitlement.
        // Raw payload/content contain personal banking data and are deliberately not retained.
        payments.saveAndFlush(payment);
        if (!"in".equals(request.transferType())
                || !properties.getBankAccountNumber().equals(request.accountNumber())
                || !properties.getBankGateway().equalsIgnoreCase(request.gateway())
                || !properties.getBankSubAccount().equals(request.subAccount() == null ? "" : request.subAccount())) {
            payment.setStatus(PaymentTransactionStatus.REJECTED);
            return;
        }
        UUID ownerId = code == null ? null : orders.findOwnerId(code).orElse(null);
        if (ownerId == null) {
            payment.setStatus(PaymentTransactionStatus.ORDER_NOT_FOUND);
            return;
        }
        // Always lock user before order, matching order creation and serializing different orders for one user.
        User owner = users.findByIdForUpdate(ownerId).orElseThrow();
        MembershipOrder order = orders.findByOrderCodeForUpdate(code).orElseThrow();
        // Lock waits must not extend the order's payment window.
        now = clock.instant();
        payment.setOrder(order);
        if (order.getStatus() == MembershipOrderStatus.PAID) {
            payment.setStatus(PaymentTransactionStatus.ORDER_ALREADY_PAID);
            return;
        }
        if (order.getStatus() == MembershipOrderStatus.PENDING && !order.getExpiresAt().isAfter(now)) {
            order.setStatus(MembershipOrderStatus.EXPIRED);
        }
        if (order.getStatus() != MembershipOrderStatus.PENDING || owner.getStatus() != UserStatus.ACTIVE
                || order.getPlanCode() == MembershipPlanCode.BASIC
                || transactionAt.isBefore(order.getCreatedAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS))
                || transactionAt.isAfter(now.plusSeconds(properties.getTimestampToleranceSeconds()))
                || !transactionAt.isBefore(order.getExpiresAt())
                || subscriptions.findActive(ownerId, now).isPresent()) {
            payment.setStatus(PaymentTransactionStatus.REJECTED);
            return;
        }
        if (!order.getAmount().equals(payment.getTransferAmount())) {
            payment.setStatus(PaymentTransactionStatus.INVALID_AMOUNT);
            return;
        }
        payment.setStatus(PaymentTransactionStatus.SUCCESS);
        order.setStatus(MembershipOrderStatus.PAID);
        order.setPaidAt(now);
        subscriptions.save(UserSubscription.builder().user(owner).order(order).planCode(order.getPlanCode())
                .status(SubscriptionStatus.ACTIVE).startedAt(now)
                .expiresAt(now.atZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .plusMonths(order.getPlanCode().getDurationMonths()).toInstant()).build());
    }

    private String resolveCode(SePayWebhookRequest request) {
        if (request.code() != null && !request.code().isBlank()) {
            String code = request.code().trim().toUpperCase(Locale.ROOT);
            return ORDER_CODE.matcher(code).matches() ? code : null;
        }
        var matcher = ORDER_CODE.matcher(request.content() == null ? "" : request.content().toUpperCase(Locale.ROOT));
        if (!matcher.find()) return null;
        String code = matcher.group();
        return matcher.find() ? null : code;
    }
}
