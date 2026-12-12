package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class ParamLackException extends BaseException {

    public ParamLackException(String message) {
        super(ModddelError.PARAM_LACK, message);
    }

}
