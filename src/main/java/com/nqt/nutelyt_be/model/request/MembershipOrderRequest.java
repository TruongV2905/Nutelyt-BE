package com.nqt.nutelyt_be.model.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.MembershipPlanCode;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MembershipOrderRequest(
        @NotNull(message = ErrorCode.Key.DATA_INVALID) MembershipPlanCode planCode) { }
