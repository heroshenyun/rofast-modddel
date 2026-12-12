package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;

public class ConfigException extends BaseException {

    public ConfigException(String message) {
        super(ModddelError.CONFIG_ERROR, message);
    }

}
