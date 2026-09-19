package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.validator.EnumValidator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RegisterRequest {

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    String fullName;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Email(message = ErrorCode.Key.DATA_INVALID)
    String email;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Size(min = 8, message = ErrorCode.Key.DATA_INVALID)
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]+$",
            message = ErrorCode.Key.INVALID_FORMAT)
    String password;


    @Past(message = ErrorCode.Key.DATA_INVALID)
    LocalDate dateOfBirth;

    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @EnumValidator(enumClass = Gender.class)
    String gender;

    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    Double heightCm;

    @NotNull(message = ErrorCode.Key.VALIDATION_ERROR)
    Double weightKg;


    @NotBlank(message = ErrorCode.Key.VALIDATION_ERROR)
    @Pattern(
            regexp = "^(0|\\+84)[0-9]{9,10}$",
            message = ErrorCode.Key.INVALID_FORMAT
    )
    String phone;
}
