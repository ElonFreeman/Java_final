package edu.cjsy.labres.exception;

/** 数据访问异常，对上层屏蔽 SQLException 细节。 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
