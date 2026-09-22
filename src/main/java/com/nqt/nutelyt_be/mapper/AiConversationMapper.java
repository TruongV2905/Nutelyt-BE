package com.nqt.nutelyt_be.mapper;
import com.nqt.nutelyt_be.entity.AiConversation;
import com.nqt.nutelyt_be.entity.AiMessage;
import com.nqt.nutelyt_be.model.response.*;
import org.mapstruct.*;
@Mapper(componentModel = "spring")
public interface AiConversationMapper {
    AiConversationResponse toResponse(AiConversation entity);
    @Mapping(target = "ai", source = "ai")
    AiMessageResponse toMessage(AiMessage entity, AiResult ai);
}

