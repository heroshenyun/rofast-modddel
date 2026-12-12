package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.IModddelError;
import lombok.Getter;

@Getter
public class BaseException extends RuntimeException {

    private final int errorCode;

    public BaseException(IModddelError errorCode, String message) {
        super(message);
        this.errorCode = errorCode.code();
    }

    public BaseException(int errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }


}
