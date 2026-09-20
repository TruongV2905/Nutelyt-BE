package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.MembershipOrder;
import com.nqt.nutelyt_be.model.response.RevenueTotals;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface MembershipOrderRepository extends JpaRepository<MembershipOrder, UUID> {
    @Query("""
            select new com.nqt.nutelyt_be.model.response.RevenueTotals(coalesce(sum(o.amount), 0L), count(o))
            from MembershipOrder o
            where o.status = com.nqt.nutelyt_be.constant.MembershipOrderStatus.PAID
              and o.currency = 'VND' and o.paidAt >= :start and o.paidAt < :end
            """)
    RevenueTotals revenue(@Param("start") Instant start, @Param("end") Instant end);

    Optional<MembershipOrder> findByOrderCodeAndUserId(String orderCode, UUID userId);
    Page<MembershipOrder> findByUserId(UUID userId, Pageable pageable);

    @Query("select o.user.id from MembershipOrder o where o.orderCode = :code")
    Optional<UUID> findOwnerId(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MembershipOrder o where o.orderCode = :code")
    Optional<MembershipOrder> findByOrderCodeForUpdate(@Param("code") String code);

    @Modifying
    @Query("update MembershipOrder o set o.status = com.nqt.nutelyt_be.constant.MembershipOrderStatus.EXPIRED where o.status = com.nqt.nutelyt_be.constant.MembershipOrderStatus.PENDING and o.expiresAt <= :now")
    int expirePending(@Param("now") Instant now);
}
