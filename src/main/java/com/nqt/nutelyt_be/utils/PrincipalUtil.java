package com.nqt.nutelyt_be.utils;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import java.security.Principal;
import java.util.UUID;
public final class PrincipalUtil {
    private PrincipalUtil() {}
    public static UUID userId(Principal principal) {
        try { return UUID.fromString(principal.getName()); }
        catch (IllegalArgumentException | NullPointerException invalid) { throw new GlobalException(ErrorCode.INVALID_TOKEN); }
    }
}

