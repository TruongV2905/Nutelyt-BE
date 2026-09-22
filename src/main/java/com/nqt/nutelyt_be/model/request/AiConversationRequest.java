package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.Size;
public record AiConversationRequest(@Size(max = 150, message = ErrorCode.Key.DATA_INVALID) String title) {}

