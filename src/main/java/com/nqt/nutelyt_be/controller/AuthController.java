package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.LoginRequest;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.service.interfaces.IAuthentication;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(
        name = "Authentication",
        description = "Public APIs for client registration and credential-based login"
)
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController {
    IAuthentication authenticationService;

    @Operation(
            summary = "Register a client account",
            description = "Creates a CLIENT user with an initial health profile and returns an access token"
    )
    @PostMapping("register")
    public ResponseEntity<APIResponse<UserResponse>> register(@RequestBody @Valid RegisterRequest request) {
        UserResponse response = authenticationService.register(request);
        return ResponseEntity.status(201)
                .body(APIResponse.response(201, "register successfully", response, true));
    }

    @Operation(
            summary = "Log in",
            description = "Authenticates an account by email and password, then returns an access token"
    )
    @PostMapping("login")
    public ResponseEntity<APIResponse<UserResponse>> login(@RequestBody @Valid LoginRequest request) {
        UserResponse response = authenticationService.login(request);
        return ResponseEntity.ok(APIResponse.response(200, "login successfully", response, true));
    }
}
