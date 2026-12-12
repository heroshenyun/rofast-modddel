package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class SystemException extends BaseException {

    public SystemException(String message) {
        super(ModddelError.SYSTEM_ERROR, message);
    }

}
