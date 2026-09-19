package com.nqt.nutelyt_be.validator;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Target({
        ElementType.FIELD,
        ElementType.PARAMETER
})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(
        validatedBy = EnumValidatorClass.class
)
public @interface EnumValidator {

    Class<? extends Enum<?>> enumClass();

    String message() default ErrorCode.Key.INVALID_ENUM;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
