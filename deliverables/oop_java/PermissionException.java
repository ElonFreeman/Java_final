package edu.cjsy.labres.exception;

/** 无权限执行该操作。 */
public class PermissionException extends BusinessException {

    public PermissionException(String message) {
        super("FORBIDDEN", message);
    }
}
