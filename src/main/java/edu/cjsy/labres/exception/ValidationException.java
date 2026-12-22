package edu.cjsy.labres.exception;

/** 参数或业务规则校验失败。 */
public class ValidationException extends BusinessException {

    public ValidationException(String message) {
        super("VALIDATION_ERROR", message);
    }
}
