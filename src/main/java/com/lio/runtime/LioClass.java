package com.lio.runtime;

import java.util.List;
import java.util.Map;

/**
 * Lio 类对象，作为构造器实现 LioCallable，支持继承和 super 调用
 */
public class LioClass implements LioCallable {

    private final String name;
    private final LioClass superclass;
    private final Map<String, LioFunction> methods;

    public LioClass(String name, LioClass superclass, Map<String, LioFunction> methods) {
        this.name = name;
        this.superclass = superclass;
        this.methods = methods;
    }

    @Override
    public Object call(Interpreter interpreter, List<Object> arguments) {
        LioInstance instance = new LioInstance(this);
        // 调用 constructor（绑定 this 和 super）
        LioFunction constructor = findMethod("constructor");
        if (constructor != null) {
            constructor.bind(instance, superclass).call(interpreter, arguments);
        }
        return instance;
    }

    @Override
    public int arity() {
        LioFunction constructor = findMethod("constructor");
        return constructor != null ? constructor.arity() : 0;
    }

    /** 查找方法，含继承链 */
    public LioFunction findMethod(String methodName) {
        if (methods.containsKey(methodName)) {
            return methods.get(methodName);
        }
        if (superclass != null) {
            return superclass.findMethod(methodName);
        }
        return null;
    }

    public String getName() {
        return name;
    }

    public LioClass getSuperclass() {
        return superclass;
    }

    @Override
    public String toString() {
        return "<class " + name + ">";
    }
}
