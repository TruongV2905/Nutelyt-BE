package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UserStatusRequest(@NotNull(message = ErrorCode.Key.VALIDATION_ERROR) UserStatus status) { }
