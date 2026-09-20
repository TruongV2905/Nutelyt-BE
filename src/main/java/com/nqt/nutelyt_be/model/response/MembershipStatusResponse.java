package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.MembershipPlanCode;
import java.time.Instant;

public record MembershipStatusResponse(MembershipPlanCode planCode, int dailyAiLimit,
                                       Instant startedAt, Instant expiresAt) { }
