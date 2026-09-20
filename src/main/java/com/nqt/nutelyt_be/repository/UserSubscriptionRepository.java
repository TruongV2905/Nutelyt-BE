package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.UserSubscription;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserSubscriptionRepository extends JpaRepository<UserSubscription, UUID> {
    @Query("select s from UserSubscription s where s.user.id = :userId and s.status = com.nqt.nutelyt_be.constant.SubscriptionStatus.ACTIVE and s.startedAt <= :now and s.expiresAt > :now")
    Optional<UserSubscription> findActive(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying
    @Query("update UserSubscription s set s.status = com.nqt.nutelyt_be.constant.SubscriptionStatus.EXPIRED where s.status = com.nqt.nutelyt_be.constant.SubscriptionStatus.ACTIVE and s.expiresAt <= :now")
    int expireActive(@Param("now") Instant now);
}
