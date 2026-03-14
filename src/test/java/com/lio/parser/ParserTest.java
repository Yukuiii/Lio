package com.lio.parser;

import com.lio.ast.Expr;
import com.lio.ast.Stmt;
import com.lio.lexer.Lexer;
import com.lio.token.Token;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 递归下降语法分析器的单元测试
 */
class ParserTest {

    /** 辅助方法：将源码解析为语句列表 */
    private List<Stmt> parse(String source) {
        List<Token> tokens = new Lexer(source).scanTokens();
        return new Parser(tokens).parse();
    }

    /** 辅助方法：解析并返回第一条语句 */
    private Stmt parseFirst(String source) {
        return parse(source).get(0);
    }

    /** 辅助方法：将源码解析为单个表达式（从表达式语句中提取） */
    private Expr parseExpr(String source) {
        Stmt stmt = parseFirst(source + ";");
        assertInstanceOf(Stmt.ExpressionStmt.class, stmt);
        return ((Stmt.ExpressionStmt) stmt).expression();
    }

    // ==================== 字面量 ====================

    @Test
    void shouldParseNumberLiteral() {
        Expr expr = parseExpr("42");
        assertInstanceOf(Expr.Literal.class, expr);
        assertEquals(42.0, ((Expr.Literal) expr).value());
    }

    @Test
    void shouldParseStringLiteral() {
        Expr expr = parseExpr("\"hello\"");
        assertInstanceOf(Expr.Literal.class, expr);
        assertEquals("hello", ((Expr.Literal) expr).value());
    }

    @Test
    void shouldParseBooleanLiterals() {
        Expr trueExpr = parseExpr("true");
        assertEquals(true, ((Expr.Literal) trueExpr).value());

        Expr falseExpr = parseExpr("false");
        assertEquals(false, ((Expr.Literal) falseExpr).value());
    }

    @Test
    void shouldParseNullLiteral() {
        Expr expr = parseExpr("null");
        assertInstanceOf(Expr.Literal.class, expr);
        assertNull(((Expr.Literal) expr).value());
    }

    @Test
    void shouldParseUndefinedAsNull() {
        Expr expr = parseExpr("undefined");
        assertInstanceOf(Expr.Literal.class, expr);
        assertNull(((Expr.Literal) expr).value());
    }

    // ==================== 运算符优先级 ====================

    @Test
    void shouldParseAdditionAndMultiplication() {
        // 1 + 2 * 3 应解析为 1 + (2 * 3)
        Expr expr = parseExpr("1 + 2 * 3");
        assertInstanceOf(Expr.Binary.class, expr);
        Expr.Binary binary = (Expr.Binary) expr;
        assertEquals("+", binary.operator().lexeme());
        // 右侧应该是 2 * 3
        assertInstanceOf(Expr.Binary.class, binary.right());
        assertEquals("*", ((Expr.Binary) binary.right()).operator().lexeme());
    }

    @Test
    void shouldParseGrouping() {
        // (1 + 2) * 3 应解析为 (1 + 2) * 3
        Expr expr = parseExpr("(1 + 2) * 3");
        assertInstanceOf(Expr.Binary.class, expr);
        Expr.Binary binary = (Expr.Binary) expr;
        assertEquals("*", binary.operator().lexeme());
        // 左侧应该是分组 (1 + 2)
        assertInstanceOf(Expr.Grouping.class, binary.left());
    }

    @Test
    void shouldParseComparisonOperators() {
        Expr expr = parseExpr("a < b");
        assertInstanceOf(Expr.Binary.class, expr);
        assertEquals("<", ((Expr.Binary) expr).operator().lexeme());
    }

    @Test
    void shouldParseEqualityOperators() {
        Expr expr = parseExpr("a == b");
        assertInstanceOf(Expr.Binary.class, expr);
        assertEquals("==", ((Expr.Binary) expr).operator().lexeme());

        expr = parseExpr("a != b");
        assertInstanceOf(Expr.Binary.class, expr);
        assertEquals("!=", ((Expr.Binary) expr).operator().lexeme());
    }

    @Test
    void shouldParseLogicalOperators() {
        Expr expr = parseExpr("a && b || c");
        // || 优先级低于 &&，所以是 (a && b) || c
        assertInstanceOf(Expr.Logical.class, expr);
        Expr.Logical logical = (Expr.Logical) expr;
        assertEquals("||", logical.operator().lexeme());
        assertInstanceOf(Expr.Logical.class, logical.left());
    }

    @Test
    void shouldParseBitwiseOperators() {
        Expr expr = parseExpr("a & b | c ^ d");
        // | 优先级最低，^ 次之，& 最高
        assertInstanceOf(Expr.Binary.class, expr);
    }

    @Test
    void shouldParseShiftOperators() {
        Expr expr = parseExpr("a << 2");
        assertInstanceOf(Expr.Binary.class, expr);
        assertEquals("<<", ((Expr.Binary) expr).operator().lexeme());

        expr = parseExpr("a >>> 1");
        assertInstanceOf(Expr.Binary.class, expr);
        assertEquals(">>>", ((Expr.Binary) expr).operator().lexeme());
    }

    // ==================== 一元运算 ====================

    @Test
    void shouldParseUnaryNegation() {
        Expr expr = parseExpr("-42");
        assertInstanceOf(Expr.Unary.class, expr);
        Expr.Unary unary = (Expr.Unary) expr;
        assertEquals("-", unary.operator().lexeme());
    }

    @Test
    void shouldParseUnaryNot() {
        Expr expr = parseExpr("!true");
        assertInstanceOf(Expr.Unary.class, expr);
        assertEquals("!", ((Expr.Unary) expr).operator().lexeme());
    }

    @Test
    void shouldParseBitwiseNot() {
        Expr expr = parseExpr("~x");
        assertInstanceOf(Expr.Unary.class, expr);
        assertEquals("~", ((Expr.Unary) expr).operator().lexeme());
    }

    @Test
    void shouldParseTypeof() {
        Expr expr = parseExpr("typeof x");
        assertInstanceOf(Expr.TypeofExpr.class, expr);
    }

    @Test
    void shouldParseVoid() {
        Expr expr = parseExpr("void 0");
        assertInstanceOf(Expr.VoidExpr.class, expr);
    }

    // ==================== 变量声明 ====================

    @Test
    void shouldParseVarDeclaration() {
        Stmt stmt = parseFirst("var x = 1;");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        Stmt.VarDeclaration decl = (Stmt.VarDeclaration) stmt;
        assertEquals("x", decl.name().lexeme());
        assertEquals("var", decl.kind().lexeme());
        assertNotNull(decl.initializer());
    }

    @Test
    void shouldParseLetDeclaration() {
        Stmt stmt = parseFirst("let y = \"hello\";");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        assertEquals("let", ((Stmt.VarDeclaration) stmt).kind().lexeme());
    }

    @Test
    void shouldParseConstDeclaration() {
        Stmt stmt = parseFirst("const PI = 3.14;");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        assertEquals("const", ((Stmt.VarDeclaration) stmt).kind().lexeme());
    }

    @Test
    void shouldParseVarWithoutInitializer() {
        Stmt stmt = parseFirst("var x;");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        assertNull(((Stmt.VarDeclaration) stmt).initializer());
    }

    // ==================== 赋值 ====================

    @Test
    void shouldParseAssignment() {
        Expr expr = parseExpr("x = 42");
        assertInstanceOf(Expr.Assign.class, expr);
        assertEquals("x", ((Expr.Assign) expr).name().lexeme());
    }

    @Test
    void shouldParseCompoundAssignment() {
        Expr expr = parseExpr("x += 1");
        assertInstanceOf(Expr.CompoundAssign.class, expr);
        assertEquals("+=", ((Expr.CompoundAssign) expr).operator().lexeme());
    }

    @Test
    void shouldParsePropertyAssignment() {
        Expr expr = parseExpr("obj.x = 1");
        assertInstanceOf(Expr.Set.class, expr);
    }

    @Test
    void shouldParseIndexAssignment() {
        Expr expr = parseExpr("arr[0] = 1");
        assertInstanceOf(Expr.IndexSet.class, expr);
    }

    // ==================== 三元表达式 ====================

    @Test
    void shouldParseTernary() {
        Expr expr = parseExpr("a ? b : c");
        assertInstanceOf(Expr.Ternary.class, expr);
    }

    // ==================== 控制流 ====================

    @Test
    void shouldParseIfStatement() {
        Stmt stmt = parseFirst("if (x > 0) { print(x); }");
        assertInstanceOf(Stmt.IfStmt.class, stmt);
        assertNotNull(((Stmt.IfStmt) stmt).condition());
        assertNotNull(((Stmt.IfStmt) stmt).thenBranch());
        assertNull(((Stmt.IfStmt) stmt).elseBranch());
    }

    @Test
    void shouldParseIfElseStatement() {
        Stmt stmt = parseFirst("if (x) { a; } else { b; }");
        assertInstanceOf(Stmt.IfStmt.class, stmt);
        assertNotNull(((Stmt.IfStmt) stmt).elseBranch());
    }

    @Test
    void shouldParseWhileLoop() {
        Stmt stmt = parseFirst("while (x > 0) { x--; }");
        assertInstanceOf(Stmt.WhileStmt.class, stmt);
    }

    @Test
    void shouldParseDoWhileLoop() {
        Stmt stmt = parseFirst("do { x++; } while (x < 10);");
        assertInstanceOf(Stmt.DoWhileStmt.class, stmt);
    }

    @Test
    void shouldParseForLoop() {
        Stmt stmt = parseFirst("for (var i = 0; i < 10; i++) { print(i); }");
        assertInstanceOf(Stmt.ForStmt.class, stmt);
        Stmt.ForStmt forStmt = (Stmt.ForStmt) stmt;
        assertNotNull(forStmt.init());
        assertNotNull(forStmt.condition());
        assertNotNull(forStmt.increment());
    }

    @Test
    void shouldParseForInLoop() {
        Stmt stmt = parseFirst("for (var key in obj) { print(key); }");
        assertInstanceOf(Stmt.ForInStmt.class, stmt);
    }

    @Test
    void shouldParseForOfLoop() {
        Stmt stmt = parseFirst("for (let item of arr) { print(item); }");
        assertInstanceOf(Stmt.ForOfStmt.class, stmt);
    }

    @Test
    void shouldParseSwitchStatement() {
        Stmt stmt = parseFirst("switch (x) { case 1: print(1); break; default: print(0); }");
        assertInstanceOf(Stmt.SwitchStmt.class, stmt);
        Stmt.SwitchStmt switchStmt = (Stmt.SwitchStmt) stmt;
        assertEquals(2, switchStmt.cases().size());
    }

    @Test
    void shouldParseBreakAndContinue() {
        List<Stmt> stmts = parse("while (true) { break; continue; }");
        Stmt.WhileStmt whileStmt = (Stmt.WhileStmt) stmts.get(0);
        Stmt.Block block = (Stmt.Block) whileStmt.body();
        assertInstanceOf(Stmt.BreakStmt.class, block.statements().get(0));
        assertInstanceOf(Stmt.ContinueStmt.class, block.statements().get(1));
    }

    // ==================== 函数 ====================

    @Test
    void shouldParseFunctionDeclaration() {
        Stmt stmt = parseFirst("function add(a, b) { return a + b; }");
        assertInstanceOf(Stmt.FunctionDecl.class, stmt);
        Stmt.FunctionDecl fn = (Stmt.FunctionDecl) stmt;
        assertEquals("add", fn.name().lexeme());
        assertEquals(2, fn.params().size());
    }

    @Test
    void shouldParseFunctionExpression() {
        // function 在语句顶层被解析为声明，需要通过赋值触发表达式解析
        Stmt stmt = parseFirst("var f = function(x) { return x; };");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        Expr init = ((Stmt.VarDeclaration) stmt).initializer();
        assertInstanceOf(Expr.FunctionExpr.class, init);
    }

    @Test
    void shouldParseArrowFunctionNoParams() {
        Expr expr = parseExpr("() => 42");
        assertInstanceOf(Expr.FunctionExpr.class, expr);
        Expr.FunctionExpr fn = (Expr.FunctionExpr) expr;
        assertEquals(0, fn.params().size());
    }

    @Test
    void shouldParseArrowFunctionSingleParam() {
        Expr expr = parseExpr("x => x + 1");
        assertInstanceOf(Expr.FunctionExpr.class, expr);
        Expr.FunctionExpr fn = (Expr.FunctionExpr) expr;
        assertEquals(1, fn.params().size());
    }

    @Test
    void shouldParseArrowFunctionMultiParams() {
        Expr expr = parseExpr("(a, b) => a + b");
        assertInstanceOf(Expr.FunctionExpr.class, expr);
        Expr.FunctionExpr fn = (Expr.FunctionExpr) expr;
        assertEquals(2, fn.params().size());
    }

    @Test
    void shouldParseArrowFunctionWithBlock() {
        Expr expr = parseExpr("(x) => { return x * 2; }");
        assertInstanceOf(Expr.FunctionExpr.class, expr);
    }

    @Test
    void shouldParseReturnStatement() {
        Stmt stmt = parseFirst("function f() { return 42; }");
        Stmt.FunctionDecl fn = (Stmt.FunctionDecl) stmt;
        assertInstanceOf(Stmt.ReturnStmt.class, fn.body().get(0));
    }

    // ==================== 类 ====================

    @Test
    void shouldParseClassDeclaration() {
        Stmt stmt = parseFirst("class Animal { speak() { print(\"woof\"); } }");
        assertInstanceOf(Stmt.ClassDecl.class, stmt);
        Stmt.ClassDecl cls = (Stmt.ClassDecl) stmt;
        assertEquals("Animal", cls.name().lexeme());
        assertEquals(1, cls.methods().size());
        assertNull(cls.superclass());
    }

    @Test
    void shouldParseClassWithInheritance() {
        Stmt stmt = parseFirst("class Dog extends Animal { bark() { print(\"woof\"); } }");
        assertInstanceOf(Stmt.ClassDecl.class, stmt);
        Stmt.ClassDecl cls = (Stmt.ClassDecl) stmt;
        assertNotNull(cls.superclass());
    }

    // ==================== 调用和属性访问 ====================

    @Test
    void shouldParseFunctionCall() {
        Expr expr = parseExpr("foo(1, 2, 3)");
        assertInstanceOf(Expr.Call.class, expr);
        assertEquals(3, ((Expr.Call) expr).arguments().size());
    }

    @Test
    void shouldParsePropertyAccess() {
        Expr expr = parseExpr("obj.prop");
        assertInstanceOf(Expr.Get.class, expr);
        assertEquals("prop", ((Expr.Get) expr).name().lexeme());
    }

    @Test
    void shouldParseIndexAccess() {
        Expr expr = parseExpr("arr[0]");
        assertInstanceOf(Expr.IndexGet.class, expr);
    }

    @Test
    void shouldParseChainedCalls() {
        Expr expr = parseExpr("obj.method(1).prop[0]");
        assertInstanceOf(Expr.IndexGet.class, expr);
    }

    @Test
    void shouldParseNewExpression() {
        Expr expr = parseExpr("new Foo(1, 2)");
        assertInstanceOf(Expr.NewExpr.class, expr);
        assertEquals(2, ((Expr.NewExpr) expr).arguments().size());
    }

    // ==================== 数组和对象 ====================

    @Test
    void shouldParseArrayLiteral() {
        Expr expr = parseExpr("[1, 2, 3]");
        assertInstanceOf(Expr.ArrayLiteral.class, expr);
        assertEquals(3, ((Expr.ArrayLiteral) expr).elements().size());
    }

    @Test
    void shouldParseEmptyArray() {
        Expr expr = parseExpr("[]");
        assertInstanceOf(Expr.ArrayLiteral.class, expr);
        assertEquals(0, ((Expr.ArrayLiteral) expr).elements().size());
    }

    @Test
    void shouldParseObjectLiteral() {
        // 对象字面量在语句顶层会被解析为块，需要通过赋值触发
        Stmt stmt = parseFirst("var obj = {a: 1, b: 2};");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        Expr init = ((Stmt.VarDeclaration) stmt).initializer();
        assertInstanceOf(Expr.ObjectLiteral.class, init);
        assertEquals(2, ((Expr.ObjectLiteral) init).properties().size());
    }

    @Test
    void shouldParseShorthandProperty() {
        Stmt stmt = parseFirst("var obj = {x};");
        assertInstanceOf(Stmt.VarDeclaration.class, stmt);
        Expr init = ((Stmt.VarDeclaration) stmt).initializer();
        assertInstanceOf(Expr.ObjectLiteral.class, init);
        Expr.ObjectLiteral obj = (Expr.ObjectLiteral) init;
        assertEquals(1, obj.properties().size());
        assertInstanceOf(Expr.Identifier.class, obj.properties().get(0).value());
    }

    // ==================== 自增自减 ====================

    @Test
    void shouldParsePrefixIncrement() {
        Expr expr = parseExpr("++x");
        assertInstanceOf(Expr.UpdateExpr.class, expr);
        assertTrue(((Expr.UpdateExpr) expr).prefix());
    }

    @Test
    void shouldParsePostfixIncrement() {
        Expr expr = parseExpr("x++");
        assertInstanceOf(Expr.UpdateExpr.class, expr);
        assertFalse(((Expr.UpdateExpr) expr).prefix());
    }

    // ==================== 异常处理 ====================

    @Test
    void shouldParseTryCatch() {
        Stmt stmt = parseFirst("try { throw \"error\"; } catch (e) { print(e); }");
        assertInstanceOf(Stmt.TryCatchStmt.class, stmt);
        Stmt.TryCatchStmt tryCatch = (Stmt.TryCatchStmt) stmt;
        assertNotNull(tryCatch.tryBlock());
        assertNotNull(tryCatch.catchBlock());
        assertNotNull(tryCatch.param());
    }

    @Test
    void shouldParseTryFinally() {
        Stmt stmt = parseFirst("try { foo(); } finally { bar(); }");
        assertInstanceOf(Stmt.TryCatchStmt.class, stmt);
        Stmt.TryCatchStmt tryCatch = (Stmt.TryCatchStmt) stmt;
        assertNull(tryCatch.catchBlock());
        assertNotNull(tryCatch.finallyBlock());
    }

    @Test
    void shouldParseTryCatchFinally() {
        Stmt stmt = parseFirst("try { a(); } catch (e) { b(); } finally { c(); }");
        assertInstanceOf(Stmt.TryCatchStmt.class, stmt);
        Stmt.TryCatchStmt tryCatch = (Stmt.TryCatchStmt) stmt;
        assertNotNull(tryCatch.catchBlock());
        assertNotNull(tryCatch.finallyBlock());
    }

    @Test
    void shouldParseThrow() {
        Stmt stmt = parseFirst("throw \"error\";");
        assertInstanceOf(Stmt.ThrowStmt.class, stmt);
    }

    // ==================== import/export ====================

    @Test
    void shouldParseNamedImport() {
        Stmt stmt = parseFirst("import { add, sub } from \"math\";");
        assertInstanceOf(Stmt.ImportStmt.class, stmt);
        Stmt.ImportStmt importStmt = (Stmt.ImportStmt) stmt;
        assertEquals(2, importStmt.specifiers().size());
        assertEquals("add", importStmt.specifiers().get(0).imported().lexeme());
    }

    @Test
    void shouldParseImportWithAlias() {
        Stmt stmt = parseFirst("import { add as plus } from \"math\";");
        assertInstanceOf(Stmt.ImportStmt.class, stmt);
        Stmt.ImportStmt importStmt = (Stmt.ImportStmt) stmt;
        assertEquals("add", importStmt.specifiers().get(0).imported().lexeme());
        assertEquals("plus", importStmt.specifiers().get(0).local().lexeme());
    }

    @Test
    void shouldParseDefaultImport() {
        Stmt stmt = parseFirst("import math from \"math\";");
        assertInstanceOf(Stmt.ImportStmt.class, stmt);
    }

    @Test
    void shouldParseExportDeclaration() {
        Stmt stmt = parseFirst("export var x = 1;");
        assertInstanceOf(Stmt.ExportStmt.class, stmt);
        assertInstanceOf(Stmt.VarDeclaration.class, ((Stmt.ExportStmt) stmt).declaration());
    }

    // ==================== this ====================

    @Test
    void shouldParseThis() {
        Expr expr = parseExpr("this");
        assertInstanceOf(Expr.ThisExpr.class, expr);
    }

    // ==================== 展开运算符 ====================

    @Test
    void shouldParseSpread() {
        Expr expr = parseExpr("...args");
        assertInstanceOf(Expr.SpreadExpr.class, expr);
    }

    // ==================== 错误情况 ====================

    @Test
    void shouldThrowOnMissingSemicolon() {
        assertThrows(ParserException.class, () -> parse("var x = 1"));
    }

    @Test
    void shouldThrowOnMissingCloseParen() {
        assertThrows(ParserException.class, () -> parse("if (x { }"));
    }

    @Test
    void shouldThrowOnInvalidAssignmentTarget() {
        assertThrows(ParserException.class, () -> parse("1 + 2 = 3;"));
    }

    @Test
    void shouldThrowOnTryWithoutCatchOrFinally() {
        assertThrows(ParserException.class, () -> parse("try { }"));
    }

    // ==================== 错误恢复 ====================

    @Test
    void shouldCollectMultipleErrors() {
        List<Token> tokens = new Lexer("var x = ;\nvar y = 1 + ;\nvar z = 1;").scanTokens();
        Parser parser = new Parser(tokens);
        List<ParserException> errors = new ArrayList<>();
        List<Stmt> stmts = parser.parseCollectingErrors(errors);

        // 应收集 2 个错误（第1行和第2行），第3行正常解析
        assertEquals(2, errors.size());
        // 正常的 var z = 1; 仍然被解析出来
        assertFalse(stmts.isEmpty());
    }

    @Test
    void shouldRecoverAndContinueParsing() {
        List<Token> tokens = new Lexer("var a = ;\nfunction foo() { return 1; }").scanTokens();
        Parser parser = new Parser(tokens);
        List<ParserException> errors = new ArrayList<>();
        List<Stmt> stmts = parser.parseCollectingErrors(errors);

        // 第一条语句有错误，但 function 声明应成功解析
        assertEquals(1, errors.size());
        assertTrue(stmts.stream().anyMatch(s -> s instanceof Stmt.FunctionDecl));
    }

    @Test
    void shouldThrowFirstErrorFromParse() {
        // parse() 应抛出第一个错误
        List<Token> tokens = new Lexer("var x = ;\nvar y = ;").scanTokens();
        Parser parser = new Parser(tokens);
        ParserException ex = assertThrows(ParserException.class, parser::parse);
        assertTrue(ex.getMessage().contains("1:9"));
    }
}
