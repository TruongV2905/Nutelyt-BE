package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.AdminUserPageRequest;
import com.nqt.nutelyt_be.model.request.UserStatusRequest;
import com.nqt.nutelyt_be.model.response.AdminUserResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import java.util.UUID;

public interface IUser {

    PageResponse<AdminUserResponse> getAll(AdminUserPageRequest request);

    AdminUserResponse updateStatus(UUID id, UserStatusRequest request);
}
