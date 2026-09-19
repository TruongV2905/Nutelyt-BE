package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.LoginRequest;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import jakarta.validation.Valid;

public interface IAuthentication {
    UserResponse register(@Valid RegisterRequest request);
    UserResponse login(@Valid LoginRequest request);
}
