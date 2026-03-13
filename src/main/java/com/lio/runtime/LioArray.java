package com.lio.runtime;

import java.util.ArrayList;
import java.util.List;

/**
 * Lio 数组包装类，支持下标访问和常用操作
 */
public class LioArray {

    private final List<Object> elements;

    public LioArray(List<Object> elements) {
        this.elements = new ArrayList<>(elements);
    }

    /** 下标访问 */
    public Object get(int index) {
        if (index < 0 || index >= elements.size()) return null;
        return elements.get(index);
    }

    /** 下标赋值 */
    public void set(int index, Object value) {
        // 自动扩容
        while (elements.size() <= index) {
            elements.add(null);
        }
        elements.set(index, value);
    }

    /** 数组长度 */
    public int length() {
        return elements.size();
    }

    /** 末尾追加元素 */
    public void push(Object value) {
        elements.add(value);
    }

    /** 弹出末尾元素 */
    public Object pop() {
        if (elements.isEmpty()) return null;
        return elements.removeLast();
    }

    public List<Object> getElements() {
        return elements;
    }

    @Override
    public String toString() {
        return elements.toString();
    }
}
