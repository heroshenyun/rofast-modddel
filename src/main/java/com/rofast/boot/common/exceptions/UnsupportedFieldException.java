package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class UnsupportedFieldException extends BaseException {

    public UnsupportedFieldException(String message) {
        super(ModddelError.UNSUPPORTED_FIELD, message);
    }

}
