package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class UnsupportedMethodException extends BaseException {

    public UnsupportedMethodException(String message) {
        super(ModddelError.UNSUPPORTED_METHOD, message);
    }

}
