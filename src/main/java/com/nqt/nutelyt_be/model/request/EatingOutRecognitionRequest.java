package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class EatingOutRecognitionRequest {
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    private MultipartFile image;
}
