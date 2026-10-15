package com.nqt.nutelyt_be.validator;

import com.nqt.nutelyt_be.constant.ErrorCode;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PastOrPresentWithToleranceValidator.class)
public @interface PastOrPresentWithTolerance {
    String message() default ErrorCode.Key.DATA_INVALID;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    long toleranceSeconds() default 60;
}
