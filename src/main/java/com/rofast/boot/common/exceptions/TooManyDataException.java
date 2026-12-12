package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class TooManyDataException extends BaseException {

    public TooManyDataException(String message) {
        super(ModddelError.TOO_MANY_DATA, message);
    }

}
