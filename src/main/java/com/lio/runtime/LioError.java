package com.lio.runtime;

import java.util.HashMap;
import java.util.Map;

/**
 * Lio 错误对象，模拟 JS 的 Error 类，携带 message 和 stack 属性
 */
public class LioError {

    private final String message;
    private final Map<String, Object> properties = new HashMap<>();

    public LioError(String message) {
        this.message = message;
        properties.put("message", message);
        properties.put("name", "Error");
        properties.put("stack", "Error: " + message);
    }

    /** 获取错误属性 */
    public Object get(String name) {
        return properties.get(name);
    }

    /** 设置错误属性 */
    public void set(String name, Object value) {
        properties.put(name, value);
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "Error: " + message;
    }
}
