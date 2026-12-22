package edu.cjsy.labres.exception;

/** 登录失败或会话无效。 */
public class AuthException extends BusinessException {

    public AuthException(String message) {
        super("AUTH_FAILED", message);
    }
}
