package com.lio.runtime;

import com.lio.ast.Stmt;
import com.lio.token.Token;

import java.util.List;

/**
 * Lio 函数对象，持有参数列表、函数体和定义时的闭包环境
 */
public class LioFunction implements LioCallable {

    private final String name;
    private final List<Token> params;
    private final List<Stmt> body;
    private final Environment closure;

    public LioFunction(String name, List<Token> params, List<Stmt> body, Environment closure) {
        this.name = name;
        this.params = params;
        this.body = body;
        this.closure = closure;
    }

    @Override
    public Object call(Interpreter interpreter, List<Object> arguments) {
        // 基于闭包环境创建函数执行作用域
        Environment env = new Environment(closure);
        for (int i = 0; i < params.size(); i++) {
            env.define(params.get(i).lexeme(), i < arguments.size() ? arguments.get(i) : null);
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
        return params.size();
    }

    /** 创建绑定了 this 的方法副本 */
    public LioFunction bind(LioInstance instance) {
        Environment env = new Environment(closure);
        env.define("this", instance);
        return new LioFunction(name, params, body, env);
    }

    @Override
    public String toString() {
        return "<function " + (name != null ? name : "anonymous") + ">";
    }
}
