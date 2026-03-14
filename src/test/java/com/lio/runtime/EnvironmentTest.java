package com.lio.runtime;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Environment 链式作用域环境的单元测试
 */
class EnvironmentTest {

    /** 验证在全局作用域中定义并获取变量 */
    @Test
    void shouldDefineAndGetVariableInGlobalScope() {
        Environment env = new Environment();
        env.define("x", 42);

        assertEquals(42, env.get("x"));
    }

    /** 验证定义多个变量并分别获取 */
    @Test
    void shouldDefineMultipleVariables() {
        Environment env = new Environment();
        env.define("a", 1);
        env.define("b", "hello");
        env.define("c", true);

        assertEquals(1, env.get("a"));
        assertEquals("hello", env.get("b"));
        assertEquals(true, env.get("c"));
    }

    /** 验证获取未定义变量时抛出异常并包含正确的错误信息 */
    @Test
    void shouldThrowWhenGettingUndefinedVariable() {
        Environment env = new Environment();

        RuntimeException exception = assertThrows(RuntimeException.class, () -> env.get("notExist"));
        assertEquals("未定义的变量: notExist", exception.getMessage());
    }

    /** 验证子作用域可以访问父作用域中的变量 */
    @Test
    void shouldAccessParentVariableFromChildScope() {
        Environment parent = new Environment();
        parent.define("x", 100);

        Environment child = new Environment(parent);

        assertEquals(100, child.get("x"));
    }

    /** 验证子作用域中定义同名变量会遮蔽父作用域的变量 */
    @Test
    void shouldShadowParentVariable() {
        Environment parent = new Environment();
        parent.define("x", "parent");

        Environment child = new Environment(parent);
        child.define("x", "child");

        // 子作用域返回自己的值
        assertEquals("child", child.get("x"));
        // 父作用域不受影响
        assertEquals("parent", parent.get("x"));
    }

    /** 验证 set 修改当前作用域中已有的变量 */
    @Test
    void shouldSetVariableInCurrentScope() {
        Environment env = new Environment();
        env.define("x", 1);

        env.set("x", 99);

        assertEquals(99, env.get("x"));
    }

    /** 验证 set 在当前作用域找不到变量时沿作用域链向上修改父作用域的变量 */
    @Test
    void shouldSetVariableInParentScopeWhenNotInCurrent() {
        Environment parent = new Environment();
        parent.define("x", "old");

        Environment child = new Environment(parent);
        // 子作用域中没有定义 x，set 应向上查找并修改父作用域
        child.set("x", "new");

        assertEquals("new", parent.get("x"));
        assertEquals("new", child.get("x"));
    }

    /** 验证 set 未定义变量时抛出异常 */
    @Test
    void shouldThrowWhenSettingUndefinedVariable() {
        Environment env = new Environment();

        RuntimeException exception = assertThrows(RuntimeException.class, () -> env.set("ghost", 42));
        assertEquals("未定义的变量: ghost", exception.getMessage());
    }

    /** 验证全局作用域的 getParent 返回 null，子作用域返回正确的父环境 */
    @Test
    void shouldReturnCorrectParent() {
        Environment global = new Environment();
        Environment child = new Environment(global);

        assertNull(global.getParent());
        assertSame(global, child.getParent());
    }

    /** 验证深层作用域链中孙子作用域可以访问祖父作用域的变量 */
    @Test
    void shouldAccessVariableInDeepScopeChain() {
        Environment grandparent = new Environment();
        grandparent.define("level", "grandparent");

        Environment parent = new Environment(grandparent);
        Environment child = new Environment(parent);

        // 跨两层作用域链获取变量
        assertEquals("grandparent", child.get("level"));
    }

    /** 验证在子作用域中定义变量不会影响父作用域 */
    @Test
    void shouldNotAffectParentWhenDefiningInChildScope() {
        Environment parent = new Environment();

        Environment child = new Environment(parent);
        child.define("onlyInChild", "value");

        // 子作用域可以访问
        assertEquals("value", child.get("onlyInChild"));
        // 父作用域无法访问该变量
        RuntimeException exception = assertThrows(RuntimeException.class, () -> parent.get("onlyInChild"));
        assertEquals("未定义的变量: onlyInChild", exception.getMessage());
    }
}
