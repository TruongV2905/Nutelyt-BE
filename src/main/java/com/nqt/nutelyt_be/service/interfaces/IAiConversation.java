package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import java.util.UUID;
public interface IAiConversation {
    AiConversationResponse create(UUID userId, AiConversationRequest request);
    AiMessageResponse send(UUID userId, UUID id, AiMessageRequest request);
    PageResponse<AiMessageResponse> history(UUID userId, UUID id, HistoryRequest request);
    PageResponse<AiConversationResponse> conversations(UUID userId, HistoryRequest request);
}

