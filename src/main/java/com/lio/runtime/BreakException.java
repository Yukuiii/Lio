package com.lio.runtime;

/**
 * 用异常实现 break 控制流跳转
 */
public class BreakException extends RuntimeException {
    public BreakException() {
        super(null, null, true, false);
    }
}
