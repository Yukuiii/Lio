package com.lio.runtime;

/**
 * 用异常实现 continue 控制流跳转
 */
public class ContinueException extends RuntimeException {
    public ContinueException() {
        super(null, null, true, false);
    }
}
