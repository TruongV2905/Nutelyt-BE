package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminUserPageRequest extends PageRequest {
    private UserStatus status;
    private Role role;
}
