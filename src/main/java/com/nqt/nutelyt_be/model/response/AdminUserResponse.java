package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record AdminUserResponse(UUID id, String code, String email, String phone, String fullName,
                                String avatarUrl, Role role, UserStatus status,
                                LocalDateTime createdAt, LocalDateTime updatedAt) { }
