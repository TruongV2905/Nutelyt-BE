package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.MembershipOrderMapper;
import com.nqt.nutelyt_be.model.request.MembershipOrderRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.request.RevenueRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import com.nqt.nutelyt_be.utils.PageUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MembershipOrderService implements IMembershipOrder {
    private final MembershipOrderRepository orders;
    private final UserRepository users;
    private final UserSubscriptionRepository subscriptions;
    private final PaymentTransactionRepository payments;
    private final MembershipOrderMapper mapper;
    private final IPaymentGateway gateway;
    private final SePayProperties properties;
    private final Clock clock;

    @Override
    public RevenueResponse revenue(RevenueRequest request) {
        if (request == null || request.getPeriod() == null) throw new GlobalException(ErrorCode.DATA_INVALID);
        var zone = ZoneId.of("Asia/Ho_Chi_Minh");
        var date = request.getDate() == null ? LocalDate.now(clock.withZone(zone)) : request.getDate();
        if (date.getYear() < 2000 || date.getYear() > 9998) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "Year must be between 2000 and 9998");
        }
        var startDate = switch (request.getPeriod()) {
            case DAY -> date;
            case MONTH -> date.withDayOfMonth(1);
            case YEAR -> date.withDayOfYear(1);
        };
        var endDate = switch (request.getPeriod()) {
            case DAY -> startDate.plusDays(1);
            case MONTH -> startDate.plusMonths(1);
            case YEAR -> startDate.plusYears(1);
        };
        RevenueTotals totals = orders.revenue(startDate.atStartOfDay(zone).toInstant(), endDate.atStartOfDay(zone).toInstant());
        return new RevenueResponse(request.getPeriod(), date, startDate, endDate.minusDays(1), zone.getId(),
                "VND", totals.totalRevenue(), totals.paidOrders(), clock.instant());
    }

    @Override
    @Transactional
    public MembershipOrderResponse create(UUID userId, MembershipOrderRequest request) {
        properties.requireConfigured();
        if (request == null || request.planCode() == null || request.planCode() == MembershipPlanCode.BASIC) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "Choose a paid membership plan");
        }
        User user = users.findByIdForUpdate(userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        if (user.getStatus() != UserStatus.ACTIVE) throw new GlobalException(ErrorCode.FORBIDDEN);
        Instant now = clock.instant();
        if (subscriptions.findActive(userId, now).isPresent()) {
            throw new GlobalException(ErrorCode.ACTIVE_SUBSCRIPTION_EXISTS);
        }
        MembershipOrder order = MembershipOrder.builder()
                .orderCode("MEM" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(java.util.Locale.ROOT))
                .user(user).planCode(request.planCode()).amount(request.planCode().getPrice())
                .status(MembershipOrderStatus.PENDING).createdAt(now)
                .expiresAt(now.plusSeconds(properties.getOrderExpirationMinutes() * 60L)).build();
        return response(orders.saveAndFlush(order), true);
    }

    @Override
    public MembershipOrderResponse get(UUID userId, String code) {
        return response(owned(userId, code), true);
    }

    @Override
    public PaymentReceiptResponse receipt(UUID userId, String code) {
        MembershipOrder order = owned(userId, code);
        if (order.getStatus() != MembershipOrderStatus.PAID) {
            throw new GlobalException(ErrorCode.CONFLICT, "Receipt is available only for paid orders");
        }
        PaymentTransaction payment = payments.findByOrderIdAndStatus(order.getId(), PaymentTransactionStatus.SUCCESS)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        return new PaymentReceiptResponse(order.getOrderCode(), order.getPlanCode(), order.getAmount(),
                order.getCurrency(), payment.getGateway(), payment.getReferenceCode(),
                payment.getSepayTransactionId(), order.getPaidAt());
    }

    @Override
    public MembershipStatusResponse current(UUID userId) {
        requireActiveUser(userId);
        return subscriptions.findActive(userId, clock.instant())
                .map(s -> new MembershipStatusResponse(s.getPlanCode(), s.getPlanCode().getDailyAiLimit(),
                        s.getStartedAt(), s.getExpiresAt()))
                .orElseGet(() -> new MembershipStatusResponse(MembershipPlanCode.BASIC,
                        MembershipPlanCode.BASIC.getDailyAiLimit(), null, null));
    }

    @Override
    public PageResponse<MembershipOrderResponse> history(UUID userId, PageRequest request) {
        requireActiveUser(userId);
        if (request == null || request.getSize() > 100 || !Set.of("createdAt", "amount", "expiresAt", "status")
                .contains(request.getSortBy() == null ? "" : request.getSortBy())) {
            throw new GlobalException(ErrorCode.DATA_INVALID);
        }
        return PageResponse.fromPage(orders.findByUserId(userId, PageUtil.createPageable(request))
                .map(order -> response(order, false)));
    }

    private MembershipOrder owned(UUID userId, String code) {
        requireActiveUser(userId);
        return orders.findByOrderCodeAndUserId(code, userId)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
    }

    private void requireActiveUser(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        if (user.getStatus() != UserStatus.ACTIVE) throw new GlobalException(ErrorCode.FORBIDDEN);
    }

    private MembershipOrderResponse response(MembershipOrder order, boolean includeInstruction) {
        MembershipOrderResponse dto = mapper.toResponse(order);
        MembershipOrderStatus status = order.getStatus() == MembershipOrderStatus.PENDING
                && !order.getExpiresAt().isAfter(clock.instant()) ? MembershipOrderStatus.EXPIRED : order.getStatus();
        PaymentInstruction instruction = includeInstruction && status == MembershipOrderStatus.PENDING
                ? gateway.createPaymentInstruction(order) : null;
        return new MembershipOrderResponse(dto.orderCode(), dto.planCode(), dto.amount(), dto.currency(),
                status, dto.createdAt(), dto.expiresAt(), dto.paidAt(), instruction);
    }
}
