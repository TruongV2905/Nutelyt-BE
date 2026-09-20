package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.UserMapper;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.RevenueTotals;
import com.nqt.nutelyt_be.repository.*;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminDashboardServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final MembershipOrderRepository orders = mock(MembershipOrderRepository.class);
    private final UserService userService = new UserService(users, Mappers.getMapper(UserMapper.class));
    private final MembershipOrderService revenueService = new MembershipOrderService(orders, users,
            null, null, null, null, null, Clock.fixed(Instant.parse("2026-09-20T18:00:00Z"), ZoneOffset.UTC));

    @Test
    void statusChangesAreIdempotentAndAdminsAreProtected() {
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).role(Role.CLIENT).status(UserStatus.ACTIVE).build();
        when(users.findByIdForUpdate(id)).thenReturn(Optional.of(user));
        assertEquals(UserStatus.BANNED, userService.updateStatus(id, new UserStatusRequest(UserStatus.BANNED)).status());
        userService.updateStatus(id, new UserStatusRequest(UserStatus.BANNED));
        verify(users, times(1)).saveAndFlush(user);
        assertEquals(UserStatus.ACTIVE, userService.updateStatus(id, new UserStatusRequest(UserStatus.ACTIVE)).status());
        user.setRole(Role.ADMIN);
        var error = assertThrows(GlobalException.class,
                () -> userService.updateStatus(id, new UserStatusRequest(UserStatus.INACTIVE)));
        assertEquals(ErrorCode.CONFLICT, error.getErrorCode());
        assertEquals(UserStatus.ACTIVE, user.getStatus());
    }

    @Test
    void unknownUserAndNullStatusAreRejected() {
        assertEquals(ErrorCode.NOT_FOUND, assertThrows(GlobalException.class,
                () -> userService.updateStatus(UUID.randomUUID(), new UserStatusRequest(UserStatus.ACTIVE))).getErrorCode());
        assertEquals(ErrorCode.DATA_INVALID, assertThrows(GlobalException.class,
                () -> userService.updateStatus(UUID.randomUUID(), new UserStatusRequest(null))).getErrorCode());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void listMapsSafeFieldsAndRejectsInvalidPaginationAndSort() {
        User user = User.builder().id(UUID.randomUUID()).email("client@example.com").password("must-not-be-exposed")
                .role(Role.CLIENT).status(UserStatus.ACTIVE).build();
        when(users.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user)));
        var request = new AdminUserPageRequest();
        var result = userService.getAll(request);
        assertEquals("client@example.com", result.getData().getFirst().email());
        assertFalse(result.toString().contains("must-not-be-exposed"));
        request.setSize(101);
        assertThrows(GlobalException.class, () -> userService.getAll(request));
        request.setSize(0);
        assertThrows(GlobalException.class, () -> userService.getAll(request));
        request.setSize(10);
        request.setPage(-1);
        assertThrows(GlobalException.class, () -> userService.getAll(request));
        request.setPage(0);
        request.setSortBy("password");
        assertThrows(GlobalException.class, () -> userService.getAll(request));
    }

    @Test
    void dayMonthAndYearUseVietnamCalendarBoundariesIncludingLeapYear() {
        assertPeriod(RevenuePeriod.DAY, "2026-09-20", "2026-09-19T17:00:00Z", "2026-09-20T17:00:00Z", "2026-09-20");
        assertPeriod(RevenuePeriod.MONTH, "2024-02-15", "2024-01-31T17:00:00Z", "2024-02-29T17:00:00Z", "2024-02-29");
        assertPeriod(RevenuePeriod.YEAR, "2026-09-20", "2025-12-31T17:00:00Z", "2026-12-31T17:00:00Z", "2026-12-31");
    }

    @Test
    void missingDateDefaultsToTodayInVietnamAndEmptyPeriodHasZeroRevenue() {
        when(orders.revenue(any(), any())).thenReturn(new RevenueTotals(0L, 0L));
        var result = revenueService.revenue(new RevenueRequest());
        assertEquals(LocalDate.parse("2026-09-21"), result.date());
        assertEquals(0, result.totalRevenue());
        assertEquals(0, result.paidOrders());
        verify(orders).revenue(Instant.parse("2026-09-20T17:00:00Z"), Instant.parse("2026-09-21T17:00:00Z"));
    }

    @Test
    void invalidRevenueInputsAreRejectedBeforeQuerying() {
        var request = new RevenueRequest();
        request.setDate(LocalDate.of(1999, 12, 31));
        assertThrows(GlobalException.class, () -> revenueService.revenue(request));
        request.setDate(LocalDate.of(9999, 1, 1));
        assertThrows(GlobalException.class, () -> revenueService.revenue(request));
        request.setDate(null);
        request.setPeriod(null);
        assertThrows(GlobalException.class, () -> revenueService.revenue(request));
        verifyNoInteractions(orders);
    }

    private void assertPeriod(RevenuePeriod period, String date, String start, String end, String lastDate) {
        var request = new RevenueRequest();
        request.setPeriod(period);
        request.setDate(LocalDate.parse(date));
        when(orders.revenue(Instant.parse(start), Instant.parse(end))).thenReturn(new RevenueTotals(649000L, 2L));
        var response = revenueService.revenue(request);
        assertEquals(649000L, response.totalRevenue());
        assertEquals(2L, response.paidOrders());
        assertEquals(LocalDate.parse(lastDate), response.toDate());
        assertEquals("Asia/Ho_Chi_Minh", response.timezone());
        verify(orders).revenue(Instant.parse(start), Instant.parse(end));
    }
}
