package com.lio.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lio 数组包装类，支持下标访问和丰富的数组操作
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

    /** 下标赋值（自动扩容） */
    public void set(int index, Object value) {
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

    /** 移除并返回首个元素 */
    public Object shift() {
        if (elements.isEmpty()) return null;
        return elements.removeFirst();
    }

    /** 在数组头部插入元素 */
    public void unshift(List<Object> items) {
        for (int i = items.size() - 1; i >= 0; i--) {
            elements.addFirst(items.get(i));
        }
    }

    /** 原地反转数组 */
    public void reverse() {
        Collections.reverse(elements);
    }

    /** 从指定位置删除指定数量的元素，返回被删除的元素列表 */
    public List<Object> splice(int start, int deleteCount) {
        if (start < 0) start = Math.max(0, elements.size() + start);
        if (start > elements.size()) start = elements.size();
        int actualDelete = Math.min(deleteCount, elements.size() - start);
        List<Object> removed = new ArrayList<>();
        for (int i = 0; i < actualDelete; i++) {
            removed.add(elements.remove(start));
        }
        return removed;
    }

    public List<Object> getElements() {
        return elements;
    }

    @Override
    public String toString() {
        return elements.toString();
    }
}
