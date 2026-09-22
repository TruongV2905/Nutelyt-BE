package com.nqt.nutelyt_be.controller;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import com.nqt.nutelyt_be.utils.PrincipalUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.UUID;
@RestController @RequestMapping("/api/ai/conversations")
@Tag(name = "AiConversation") @SecurityRequirement(name = "api")
@PreAuthorize("hasAnyRole('CLIENT','ADMIN')") @RequiredArgsConstructor
public class AiConversationController {
    private final IAiConversation service;


    @PostMapping @Operation(summary = "Create my nutrition conversation")
    public ResponseEntity<APIResponse<AiConversationResponse>> create(Principal principal, @RequestBody @Valid AiConversationRequest request) {
        return ResponseEntity.status(201).body(APIResponse.response(201, "conversation created", service.create(PrincipalUtil.userId(principal), request), true));
    }
    @GetMapping @Operation(summary = "List my conversations")
    public ResponseEntity<APIResponse<PageResponse<AiConversationResponse>>> conversations(Principal principal,
            @ParameterObject @ModelAttribute @Valid HistoryRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "conversations", service.conversations(PrincipalUtil.userId(principal), request), true));
    }
    @PostMapping("/{id}/messages") @Operation(summary = "Send a message using bounded history and structured health context")
    public ResponseEntity<APIResponse<AiMessageResponse>> send(Principal principal, @PathVariable UUID id,
            @RequestBody @Valid AiMessageRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "assistant reply", service.send(PrincipalUtil.userId(principal), id, request), true));
    }
    @GetMapping("/{id}/messages") @Operation(summary = "Read my conversation messages")
    public ResponseEntity<APIResponse<PageResponse<AiMessageResponse>>> history(Principal principal, @PathVariable UUID id,
            @ParameterObject @ModelAttribute @Valid HistoryRequest request) {
        return ResponseEntity.ok(APIResponse.response(200, "messages", service.history(PrincipalUtil.userId(principal), id, request), true));
    }
}

