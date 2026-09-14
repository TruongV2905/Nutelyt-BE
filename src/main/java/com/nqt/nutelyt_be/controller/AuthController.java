package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.LoginRequest;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.service.implement.AuthenticationService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin("*")
@SecurityRequirement(name = "api")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController {
    AuthenticationService authenticationService;


    @PostMapping("register")
    public ResponseEntity<APIResponse<UserResponse>> register (@RequestBody @Valid RegisterRequest request){
        UserResponse response = authenticationService.register(request);
        return ResponseEntity.status(201)
                .body(
                        APIResponse.response(
                                201,"register successfully",response,true
                        ));
    }
    //***note: @RequestBody: để nhận dữ liệu từ client gửi lên
    //nhánh register:
    //API của login
    @PostMapping("login")
    public ResponseEntity<APIResponse<UserResponse>> login (@RequestBody @Valid LoginRequest request){
        UserResponse response = authenticationService.login(request);
        return ResponseEntity.status(201)
                .body(
                        APIResponse.response(
                                201,"login successfully",response,true
                        ));
    }
}
