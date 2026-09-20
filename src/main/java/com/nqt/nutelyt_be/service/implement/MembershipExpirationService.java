package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.repository.MembershipOrderRepository;
import com.nqt.nutelyt_be.repository.UserSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;

@Service
@RequiredArgsConstructor
public class MembershipExpirationService {
    private final MembershipOrderRepository orders;
    private final UserSubscriptionRepository subscriptions;
    private final Clock clock;

    @Scheduled(fixedDelayString = "\u0024{app.sepay.expiration-check-ms:60000}")
    @Transactional
    public void expire() {
        orders.expirePending(clock.instant());
        subscriptions.expireActive(clock.instant());
    }
}
