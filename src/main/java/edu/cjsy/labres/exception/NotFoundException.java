package edu.cjsy.labres.exception;

/** 目标资源不存在。 */
public class NotFoundException extends BusinessException {

    public NotFoundException(String message) {
        super("NOT_FOUND", message);
    }
}
