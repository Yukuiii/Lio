package com.lio.runtime;

/**
 * Lio throw 语句抛出的异常，携带原始错误值（支持字符串和 LioError 对象）
 */
public class LioRuntimeException extends RuntimeException {

    private final Object value;

    public LioRuntimeException(Object value) {
        super(value != null ? value.toString() : "undefined");
        this.value = value;
    }

    /** 获取 throw 抛出的原始值 */
    public Object getValue() {
        return value;
    }
}
