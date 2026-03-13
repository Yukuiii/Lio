package com.lio.runtime;

import java.util.HashMap;
import java.util.Map;

/**
 * 链式作用域环境，支持词法作用域和闭包
 */
public class Environment {

    private final Environment parent;
    private final Map<String, Object> values = new HashMap<>();

    /** 创建全局作用域 */
    public Environment() {
        this.parent = null;
    }

    /** 创建子作用域 */
    public Environment(Environment parent) {
        this.parent = parent;
    }

    /** 在当前作用域定义变量 */
    public void define(String name, Object value) {
        values.put(name, value);
    }

    /** 获取变量值，沿作用域链向上查找 */
    public Object get(String name) {
        if (values.containsKey(name)) {
            return values.get(name);
        }
        if (parent != null) {
            return parent.get(name);
        }
        throw new RuntimeException("未定义的变量: " + name);
    }

    /** 设置已有变量的值，沿作用域链向上查找 */
    public void set(String name, Object value) {
        if (values.containsKey(name)) {
            values.put(name, value);
            return;
        }
        if (parent != null) {
            parent.set(name, value);
            return;
        }
        throw new RuntimeException("未定义的变量: " + name);
    }

    public Environment getParent() {
        return parent;
    }
}
