package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class NotFoundException extends BaseException {

    public NotFoundException(String message) {
        super(ModddelError.NOT_FOUND, message);
    }

}
