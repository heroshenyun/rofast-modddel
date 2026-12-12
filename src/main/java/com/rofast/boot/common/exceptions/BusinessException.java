package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.IModddelError;
import com.rofast.boot.common.result.ModddelError;

public class BusinessException extends BaseException {

    public BusinessException(String message) {
        super(ModddelError.SYSTEM_ERROR, message);
    }

    public BusinessException(IModddelError errorCode, String message) {
        super(errorCode, message);
    }

}
