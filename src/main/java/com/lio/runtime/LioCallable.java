package com.lio.runtime;

import java.util.List;

/**
 * 可调用对象接口（函数、类构造器、内置函数）
 */
public interface LioCallable {

    /** 执行调用 */
    Object call(Interpreter interpreter, List<Object> arguments);

    /** 形参数量，-1 表示可变参数 */
    int arity();
}
