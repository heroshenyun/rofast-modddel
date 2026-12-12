package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class CodingException extends BaseException {

    public CodingException(String message) {
        super(ModddelError.CODING_ERROR, message);
    }

}
