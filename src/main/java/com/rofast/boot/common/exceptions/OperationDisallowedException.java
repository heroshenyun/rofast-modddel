package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class OperationDisallowedException extends BaseException {

    public OperationDisallowedException(String message) {
        super(ModddelError.OPERATION_NOT_ALLOWED, message);
    }

}
