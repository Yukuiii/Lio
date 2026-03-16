package com.lio.runtime;

import java.util.HashMap;
import java.util.Map;

/**
 * Lio 对象实例，持有所属类和实例属性
 */
public class LioInstance {

    private final LioClass lioClass;
    private final Map<String, Object> fields = new HashMap<>();

    public LioInstance(LioClass lioClass) {
        this.lioClass = lioClass;
    }

    /** 获取属性：先查实例字段，再查类方法（绑定 this 和 super） */
    public Object get(String name) {
        if (fields.containsKey(name)) {
            return fields.get(name);
        }
        LioFunction method = lioClass.findMethod(name);
        if (method != null) {
            return method.bind(this, lioClass.getSuperclass());
        }
        throw new RuntimeException("未定义的属性: " + name);
    }

    /** 设置实例属性 */
    public void set(String name, Object value) {
        fields.put(name, value);
    }

    public LioClass getLioClass() {
        return lioClass;
    }

    @Override
    public String toString() {
        return "<" + lioClass.getName() + " instance>";
    }
}
