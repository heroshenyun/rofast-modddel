package com.rofast.boot.controller.support;

import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.common.exceptions.BaseException;
import com.rofast.boot.tools.ThreadLocalTools;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import com.rofast.boot.common.result.Result;

/**
 * This is a global exception handler for the whole application.
 * It catches all exceptions and returns a standardized error response.
 */
@Log4j2
@ControllerAdvice
public class GlobalExceptionHandler {
    /**
     * This method handles all exceptions and returns a standardized error response.
     * It logs the exception details, including its type and message.
     * If the exception is an instance of {@link BaseException}, it uses the specific code from the exception.
     * Otherwise, it logs as a general server error with a {@code 500 status code}.
     *
     * @param e The exception to be handled.
     * @return A {@link Result} object containing the error details.
     */
    @ExceptionHandler(Exception.class)
    @ResponseBody
    @SuppressWarnings("unchecked")
    public Result<Object> error(Exception e) {

        if (e instanceof BaseException baseException && baseException.getErrorCode() == ModddelError.UNAUTHORIZED.code()) {
            log.error("parsedInfo:{}", ThreadLocalTools.getMap());
            return Result.error(baseException.getErrorCode(), baseException.getMessage());
        }

        log.error(e);
        Throwable cause = getRootCause(e);
        if (cause instanceof BaseException baseCause) {
            log.error("controller捕获absException:", cause);
            return Result.error(baseCause.getErrorCode(), baseCause.getMessage());
        }
        log.error("controller捕获exception:", cause);
        return Result.serverError(cause.getMessage());
    }

    public static Throwable getRootCause(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }
}
