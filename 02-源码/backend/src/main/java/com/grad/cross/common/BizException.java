package com.grad.cross.common;

/** 业务异常，统一由 GlobalExceptionHandler 转换为 R.fail。 */
public class BizException extends RuntimeException {
    private final int code;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
