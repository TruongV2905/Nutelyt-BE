package com.nqt.nutelyt_be.controller;

import com.nqt.nutelyt_be.model.request.HealthProfileRequest;
import com.nqt.nutelyt_be.model.request.ProfileAllergiesRequest;
import com.nqt.nutelyt_be.model.response.APIResponse;
import com.nqt.nutelyt_be.model.response.HealthProfileResponse;
import com.nqt.nutelyt_be.service.interfaces.IHealthProfile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/health-profiles")
@SecurityRequirement(name = "api")
@Tag(
        name = "Health Profiles",
        description = "APIs for viewing and updating the authenticated user's health status"
)
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HealthProfileController {
    IHealthProfile healthProfileService;

    @Operation(
            summary = "Update my allergies",
            description = "Replaces selected active allergies and private custom allergy names for the authenticated user. Empty or omitted lists clear the corresponding selections"
    )
    @PutMapping("/me/allergies")
    public ResponseEntity<APIResponse<HealthProfileResponse>> updateAllergies(
            Principal principal,
            @RequestBody @Valid ProfileAllergiesRequest request
    ) {
        HealthProfileResponse response = healthProfileService.updateAllergies(principal.getName(), request);
        return ResponseEntity.ok(APIResponse.response(200, "update profile allergies successfully", response, true));
    }

    @Operation(
            summary = "Get my health profile",
            description = "Returns the authenticated user's name, age, gender, metrics, diet, health goal, medical conditions and allergies"
    )
    @GetMapping("/me")
    public ResponseEntity<APIResponse<HealthProfileResponse>> getCurrent(Principal principal) {
        HealthProfileResponse response = healthProfileService.getCurrent(principal.getName());
        return ResponseEntity.ok(APIResponse.response(200, "get health profile successfully", response, true));
    }

    @Operation(
            summary = "Update my health status",
            description = "Atomically replaces metrics, activity level, diet, health goal, medical conditions and allergies"
    )
    @PutMapping("/me/status")
    public ResponseEntity<APIResponse<HealthProfileResponse>> updateStatus(
            Principal principal,
            @RequestBody @Valid HealthProfileRequest request
    ) {
        HealthProfileResponse response = healthProfileService.updateStatus(principal.getName(), request);
        return ResponseEntity.ok(APIResponse.response(200, "update health profile successfully", response, true));
    }

    @Operation(
            summary = "Change my diet",
            description = "Assigns one active diet to the authenticated user's health profile"
    )
    @PutMapping("/me/diet/{dietId}")
    public ResponseEntity<APIResponse<HealthProfileResponse>> updateDiet(
            Principal principal,
            @Parameter(description = "Active diet identifier", required = true) @PathVariable UUID dietId
    ) {
        HealthProfileResponse response = healthProfileService.updateDiet(principal.getName(), dietId);
        return ResponseEntity.ok(APIResponse.response(200, "update profile diet successfully", response, true));
    }

    @Operation(
            summary = "Remove my diet",
            description = "Clears the optional diet selection from the authenticated user's health profile"
    )
    @DeleteMapping("/me/diet")
    public ResponseEntity<APIResponse<HealthProfileResponse>> removeDiet(Principal principal) {
        HealthProfileResponse response = healthProfileService.removeDiet(principal.getName());
        return ResponseEntity.ok(APIResponse.response(200, "remove profile diet successfully", response, true));
    }

    @Operation(
            summary = "Change my health goal",
            description = "Assigns one active health goal to the authenticated user's health profile"
    )
    @PutMapping("/me/health-goal/{healthGoalId}")
    public ResponseEntity<APIResponse<HealthProfileResponse>> updateHealthGoal(
            Principal principal,
            @Parameter(description = "Active health-goal identifier", required = true)
            @PathVariable UUID healthGoalId
    ) {
        HealthProfileResponse response = healthProfileService.updateHealthGoal(
                principal.getName(),
                healthGoalId
        );
        return ResponseEntity.ok(
                APIResponse.response(200, "update profile health goal successfully", response, true)
        );
    }

    @Operation(
            summary = "Add a medical condition",
            description = "Adds one active medical condition to the authenticated user's health profile"
    )
    @PostMapping("/me/medical-conditions/{medicalConditionId}")
    public ResponseEntity<APIResponse<HealthProfileResponse>> addMedicalCondition(
            Principal principal,
            @Parameter(description = "Active medical-condition identifier", required = true)
            @PathVariable UUID medicalConditionId
    ) {
        HealthProfileResponse response = healthProfileService.addMedicalCondition(
                principal.getName(),
                medicalConditionId
        );
        return ResponseEntity.ok(
                APIResponse.response(200, "add profile medical condition successfully", response, true)
        );
    }

    @Operation(
            summary = "Remove a medical condition",
            description = "Removes one optional medical condition from the authenticated user's health profile"
    )
    @DeleteMapping("/me/medical-conditions/{medicalConditionId}")
    public ResponseEntity<APIResponse<HealthProfileResponse>> removeMedicalCondition(
            Principal principal,
            @Parameter(description = "Assigned medical-condition identifier", required = true)
            @PathVariable UUID medicalConditionId
    ) {
        HealthProfileResponse response = healthProfileService.removeMedicalCondition(
                principal.getName(),
                medicalConditionId
        );
        return ResponseEntity.ok(
                APIResponse.response(200, "remove profile medical condition successfully", response, true)
        );
    }
}
