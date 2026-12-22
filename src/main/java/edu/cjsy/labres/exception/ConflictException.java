package edu.cjsy.labres.exception;

/** 资源状态冲突（重复预约、唯一约束冲突等）。 */
public class ConflictException extends BusinessException {

    public ConflictException(String message) {
        super("CONFLICT", message);
    }
}
