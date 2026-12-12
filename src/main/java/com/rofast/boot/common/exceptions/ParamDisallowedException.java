package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class ParamDisallowedException extends BaseException {

    public ParamDisallowedException(String message) {
        super(ModddelError.PARAM_INVALID, message);
    }

}
