package edu.cjsy.labres.exception;

/**
 * 业务异常基类：携带机器可读错误码，由协议层统一转换为失败响应。
 */
public class BusinessException extends RuntimeException {

    private final String code;

    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
