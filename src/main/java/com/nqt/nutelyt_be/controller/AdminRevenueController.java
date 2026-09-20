package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.RevenueRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.RevenueResponse;
import com.nqt.nutelyt_be.service.interfaces.IMembershipOrder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/revenue")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "api")
@Tag(name = "Admin Revenue", description = "Paid membership revenue for the admin dashboard")
@RequiredArgsConstructor
public class AdminRevenueController {
    private final IMembershipOrder membershipService;

    @GetMapping
    @Operation(summary = "Get revenue", description = "ADMIN only. Sum PAID VND orders by paidAt for the DAY, MONTH or YEAR containing date, in Asia/Ho_Chi_Minh. Defaults to today")
    public ResponseEntity<APIResponse<RevenueResponse>> revenue(
            @ParameterObject @ModelAttribute @Valid RevenueRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "get revenue successfully", membershipService.revenue(request), true));
    }
}
