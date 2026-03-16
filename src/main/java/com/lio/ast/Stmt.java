package com.lio.ast;

import com.lio.token.Token;

import java.util.List;

/**
 * 语句 AST 节点的 sealed interface，所有语句类型均为其 permits 的 record
 */
public sealed interface Stmt {

    /** 表达式语句 */
    record ExpressionStmt(Expr expression) implements Stmt {}

    /** 变量声明：var/let/const name = initializer */
    record VarDeclaration(Token name, Token kind, Expr initializer) implements Stmt {}

    /** 解构赋值声明：var {a, b} = obj 或 var [x, y] = arr */
    record DestructuringDecl(Token kind, List<DestructureTarget> targets, Expr initializer, boolean isArray) implements Stmt {}

    /** 块语句 */
    record Block(List<Stmt> statements) implements Stmt {}

    /** if 语句 */
    record IfStmt(Expr condition, Stmt thenBranch, Stmt elseBranch) implements Stmt {}

    /** while 循环 */
    record WhileStmt(Expr condition, Stmt body) implements Stmt {}

    /** do-while 循环 */
    record DoWhileStmt(Stmt body, Expr condition) implements Stmt {}

    /** for 循环 */
    record ForStmt(Stmt init, Expr condition, Expr increment, Stmt body) implements Stmt {}

    /** for-in 循环 */
    record ForInStmt(Token name, Expr iterable, Stmt body) implements Stmt {}

    /** for-of 循环 */
    record ForOfStmt(Token name, Expr iterable, Stmt body) implements Stmt {}

    /** 函数声明（参数支持默认值和 rest） */
    record FunctionDecl(Token name, List<Expr.Param> params, List<Stmt> body) implements Stmt {}

    /** return 语句 */
    record ReturnStmt(Token keyword, Expr value) implements Stmt {}

    /** class 声明 */
    record ClassDecl(Token name, Expr superclass, List<FunctionDecl> methods) implements Stmt {}

    /** break 语句 */
    record BreakStmt(Token keyword) implements Stmt {}

    /** continue 语句 */
    record ContinueStmt(Token keyword) implements Stmt {}

    /** switch 语句 */
    record SwitchStmt(Expr subject, List<CaseClause> cases) implements Stmt {}

    /** throw 语句 */
    record ThrowStmt(Expr value) implements Stmt {}

    /** try-catch-finally 语句 */
    record TryCatchStmt(List<Stmt> tryBlock, Token param, List<Stmt> catchBlock, List<Stmt> finallyBlock) implements Stmt {}

    /** import 语句 */
    record ImportStmt(List<ImportSpecifier> specifiers, Token source) implements Stmt {}

    /** export 语句 */
    record ExportStmt(Stmt declaration) implements Stmt {}

    /** switch 分支子句 */
    record CaseClause(Expr value, List<Stmt> body) {}

    /** import 说明符 */
    record ImportSpecifier(Token imported, Token local) {}

    /** 解构目标（属性名/变量名对） */
    record DestructureTarget(Token key, Token alias, Expr defaultValue) {}
}
