package com.nqt.nutelyt_be.utils;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
@Component @RequiredArgsConstructor
public class NutritionSnapshotCodec {
    private final ObjectMapper mapper;
    public String write(Object value) { return mapper.writeValueAsString(value); }
    public <T> T read(String json, Class<T> type) {
        if (json == null) throw new GlobalException(ErrorCode.CONFLICT, "snapshot unavailable for legacy record");
        return mapper.readValue(json, type);
    }
}

