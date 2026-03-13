package com.lio.runtime;

/**
 * 用异常实现 return 控制流跳转
 */
public class ReturnException extends RuntimeException {

    private final Object value;

    public ReturnException(Object value) {
        super(null, null, true, false); // 禁用堆栈跟踪以提高性能
        this.value = value;
    }

    public Object getValue() {
        return value;
    }
}
