package com.lio.runtime;

import com.lio.ast.Expr;
import com.lio.ast.Stmt;

import java.util.ArrayList;
import java.util.List;

/**
 * Lio 函数对象，持有参数列表（支持默认值/rest）、函数体和定义时的闭包环境
 */
public class LioFunction implements LioCallable {

    private final String name;
    private final List<Expr.Param> params;
    private final List<Stmt> body;
    private final Environment closure;

    public LioFunction(String name, List<Expr.Param> params, List<Stmt> body, Environment closure) {
        this.name = name;
        this.params = params;
        this.body = body;
        this.closure = closure;
    }

    @Override
    public Object call(Interpreter interpreter, List<Object> arguments) {
        // 基于闭包环境创建函数执行作用域（标记为函数级）
        Environment env = new Environment(closure);
        env.setFunctionScope(true);

        for (int i = 0; i < params.size(); i++) {
            Expr.Param param = params.get(i);
            if (param.rest()) {
                // rest 参数：收集剩余实参为 LioArray
                List<Object> rest = new ArrayList<>();
                for (int j = i; j < arguments.size(); j++) {
                    rest.add(arguments.get(j));
                }
                env.define(param.name().lexeme(), new LioArray(rest));
                break;
            }
            if (i < arguments.size()) {
                env.define(param.name().lexeme(), arguments.get(i));
            } else if (param.defaultValue() != null) {
                // 有默认值：在函数环境中求值默认表达式
                env.define(param.name().lexeme(), interpreter.evaluate(param.defaultValue()));
            } else {
                env.define(param.name().lexeme(), null);
            }
        }
        try {
            interpreter.executeBlock(body, env);
        } catch (ReturnException ret) {
            return ret.getValue();
        }
        return null;
    }

    @Override
    public int arity() {
        // rest 参数时为可变参数
        for (Expr.Param param : params) {
            if (param.rest()) return -1;
        }
        // 只统计无默认值的必需参数数量
        int required = 0;
        for (Expr.Param param : params) {
            if (param.defaultValue() == null) required++;
        }
        // 如果有默认参数，标记为可变参数
        return required < params.size() ? -1 : params.size();
    }

    /** 创建绑定了 this 的方法副本 */
    public LioFunction bind(LioInstance instance) {
        Environment env = new Environment(closure);
        env.define("this", instance);
        return new LioFunction(name, params, body, env);
    }

    /** 创建绑定了 this 和 super 的方法副本 */
    public LioFunction bind(LioInstance instance, LioClass superclass) {
        Environment env = new Environment(closure);
        env.define("this", instance);
        if (superclass != null) {
            env.define("super", superclass);
        }
        return new LioFunction(name, params, body, env);
    }

    public Environment getClosure() {
        return closure;
    }

    @Override
    public String toString() {
        return "<function " + (name != null ? name : "anonymous") + ">";
    }
}
