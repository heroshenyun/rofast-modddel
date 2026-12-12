package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class ResourceExistsException extends BaseException {

    public ResourceExistsException(String message) {
        super(ModddelError.RESOURCE_EXISTS, message);
    }

}
