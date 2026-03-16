package com.lio.runtime;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 链式作用域环境，支持词法作用域、闭包、const 保护和函数级作用域
 */
public class Environment {

    private final Environment parent;
    private final Map<String, Object> values = new HashMap<>();
    /** 记录 const 声明的变量名，禁止重新赋值 */
    private final Set<String> constants = new HashSet<>();
    /** 标记此环境是否为函数级作用域（全局/函数体顶层） */
    private boolean functionScope = false;

    /** 创建全局作用域（函数级） */
    public Environment() {
        this.parent = null;
        this.functionScope = true;
    }

    /** 创建子作用域 */
    public Environment(Environment parent) {
        this.parent = parent;
    }

    /** 在当前作用域定义变量 */
    public void define(String name, Object value) {
        values.put(name, value);
    }

    /** 定义 const 变量（不可重新赋值） */
    public void defineConst(String name, Object value) {
        values.put(name, value);
        constants.add(name);
    }

    /** 定义 var 变量：提升到最近的函数级作用域 */
    public void defineVar(String name, Object value) {
        Environment target = this;
        while (target != null && !target.functionScope) {
            target = target.parent;
        }
        if (target != null) {
            target.values.put(name, value);
        } else {
            // 兜底：定义在当前环境
            values.put(name, value);
        }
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
            if (constants.contains(name)) {
                throw new RuntimeException("无法对 const 变量 '" + name + "' 重新赋值");
            }
            values.put(name, value);
            return;
        }
        if (parent != null) {
            parent.set(name, value);
            return;
        }
        throw new RuntimeException("未定义的变量: " + name);
    }

    /** 标记此环境为函数级作用域 */
    public void setFunctionScope(boolean functionScope) {
        this.functionScope = functionScope;
    }

    public boolean isFunctionScope() {
        return functionScope;
    }

    public Environment getParent() {
        return parent;
    }
}
