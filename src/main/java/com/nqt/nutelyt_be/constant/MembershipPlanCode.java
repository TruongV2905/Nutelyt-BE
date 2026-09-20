package com.nqt.nutelyt_be.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MembershipPlanCode {
    BASIC(
            0L,
            0,
            5
    ),

    PREMIUM_MONTHLY(
            59_000L,
            1,
            50
    ),

    PREMIUM_YEARLY(
            590_000L,
            12,
            100
    );

    private final long price;

    private final int durationMonths;

    private final int dailyAiLimit;
}
