package com.lio.ast;

import com.lio.token.Token;

import java.util.List;

/**
 * 表达式 AST 节点的 sealed interface，所有表达式类型均为其 permits 的 record
 */
public sealed interface Expr {

    /** 字面量：数字、字符串、布尔、null、undefined */
    record Literal(Object value) implements Expr {}

    /** 变量引用 */
    record Identifier(Token name) implements Expr {}

    /** 一元运算：!x, -x, ~x */
    record Unary(Token operator, Expr operand) implements Expr {}

    /** 二元运算：a + b, a == b */
    record Binary(Expr left, Token operator, Expr right) implements Expr {}

    /** 逻辑运算：&& || （短路求值） */
    record Logical(Expr left, Token operator, Expr right) implements Expr {}

    /** 括号分组 */
    record Grouping(Expr expression) implements Expr {}

    /** 赋值表达式：a = 1 */
    record Assign(Token name, Expr value) implements Expr {}

    /** 复合赋值：a += 1, a -= 2 */
    record CompoundAssign(Token name, Token operator, Expr value) implements Expr {}

    /** 三元表达式：a ? b : c */
    record Ternary(Expr condition, Expr thenBranch, Expr elseBranch) implements Expr {}

    /** 函数调用：f(a, b) */
    record Call(Expr callee, Token paren, List<Expr> arguments) implements Expr {}

    /** 属性访问：obj.prop */
    record Get(Expr object, Token name) implements Expr {}

    /** 属性赋值：obj.prop = val */
    record Set(Expr object, Token name, Expr value) implements Expr {}

    /** 下标访问：arr[0] */
    record IndexGet(Expr object, Expr index) implements Expr {}

    /** 下标赋值：arr[0] = val */
    record IndexSet(Expr object, Expr index, Expr value) implements Expr {}

    /** 数组字面量：[1, 2, 3] */
    record ArrayLiteral(List<Expr> elements) implements Expr {}

    /** 对象字面量：{key: value} */
    record ObjectLiteral(List<Property> properties) implements Expr {}

    /** 函数表达式 / 箭头函数（参数支持默认值） */
    record FunctionExpr(Token name, List<Param> params, List<Stmt> body) implements Expr {}

    /** new 表达式：new Foo(args) */
    record NewExpr(Expr callee, List<Expr> arguments) implements Expr {}

    /** this 引用 */
    record ThisExpr(Token keyword) implements Expr {}

    /** super 引用：super() 或 super.method() */
    record SuperExpr(Token keyword, Token method) implements Expr {}

    /** 自增/自减：i++, --j */
    record UpdateExpr(Token operator, Expr operand, boolean prefix) implements Expr {}

    /** typeof 运算 */
    record TypeofExpr(Expr operand) implements Expr {}

    /** delete 运算 */
    record DeleteExpr(Expr operand) implements Expr {}

    /** void 运算 */
    record VoidExpr(Expr operand) implements Expr {}

    /** 展开运算符：...args */
    record SpreadExpr(Expr operand) implements Expr {}

    /** 模板字符串字面量（支持 ${expr} 插值） */
    record TemplateLiteral(List<String> strings, List<Expr> expressions) implements Expr {}

    /** 对象属性 */
    record Property(Token key, Expr value, boolean computed) {}

    /** 函数参数（支持默认值和 rest） */
    record Param(Token name, Expr defaultValue, boolean rest) {}
}
