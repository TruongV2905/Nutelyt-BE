package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.service.interfaces.IUser;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "api")
@Tag(name = "Admin Users", description = "Admin dashboard user management")
@RequiredArgsConstructor
@FieldDefaults(
        makeFinal = true,
        level = AccessLevel.PRIVATE
)
public class UserController {

    IUser userService;

    @GetMapping
    @Operation(summary = "List users", description = "ADMIN only. Paginate, search and filter accounts without exposing passwords or health profiles")
    public ResponseEntity<APIResponse<PageResponse<AdminUserResponse>>> getAll(
            @ParameterObject @ModelAttribute @Valid AdminUserPageRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "get users successfully", userService.getAll(request), true));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change user status", description = "ADMIN only. Set a CLIENT account to ACTIVE, INACTIVE or BANNED; ADMIN accounts cannot be changed")
    public ResponseEntity<APIResponse<AdminUserResponse>> updateStatus(
            @Parameter(description = "User UUID", required = true) @PathVariable UUID id,
            @RequestBody @Valid UserStatusRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "update user status successfully", userService.updateStatus(id, request), true));
    }
}
