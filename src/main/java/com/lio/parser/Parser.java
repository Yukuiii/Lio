package com.lio.parser;

import java.util.ArrayList;
import java.util.List;

import com.lio.ast.Expr;
import com.lio.ast.Stmt;
import com.lio.token.Token;
import com.lio.token.TokenType;

/**
 * 递归下降语法分析器，将 Token 序列解析为 AST
 */
public class Parser {

    private final List<Token> tokens;
    /** 当前 Token 下标 */
    private int current = 0;
    /** 解析过程中收集的错误列表 */
    private final List<ParserException> errors = new ArrayList<>();

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /** 解析整个程序，返回语句列表；若有错误则抛出首个错误 */
    public List<Stmt> parse() {
        List<Stmt> statements = new ArrayList<>();
        while (!isAtEnd()) {
            Stmt decl = safeDeclaration();
            if (decl != null) {
                statements.add(decl);
            }
        }
        if (!errors.isEmpty()) {
            throw errors.getFirst();
        }
        return statements;
    }

    /** 解析整个程序，返回语句列表，同时将所有错误收集到 errors 列表 */
    public List<Stmt> parseCollectingErrors(List<ParserException> errors) {
        List<Stmt> statements = new ArrayList<>();
        while (!isAtEnd()) {
            Stmt decl = safeDeclaration();
            if (decl != null) {
                statements.add(decl);
            }
        }
        errors.addAll(this.errors);
        return statements;
    }

    /** 安全解析声明：遇到错误时记录并同步到下一个语句边界 */
    private Stmt safeDeclaration() {
        try {
            return declaration();
        } catch (ParserException e) {
            errors.add(e);
            synchronize();
            return null;
        }
    }

    /** 错误恢复：跳过 Token 直到下一个语句边界 */
    private void synchronize() {
        advance();
        while (!isAtEnd()) {
            if (previous().type() == TokenType.SEMICOLON) return;
            switch (peek().type()) {
                case VAR, LET, CONST, FUNCTION, CLASS, IF, WHILE, DO,
                     FOR, RETURN, BREAK, CONTINUE, SWITCH, THROW, TRY,
                     IMPORT, EXPORT -> { return; }
                default -> advance();
            }
        }
    }

    /** 获取解析过程中收集的错误列表 */
    public List<ParserException> getErrors() {
        return errors;
    }

    // ==================== 声明 / 语句解析 ====================

    /** 解析声明或语句 */
    private Stmt declaration() {
        if (match(TokenType.VAR, TokenType.LET, TokenType.CONST)) return varDeclaration();
        if (match(TokenType.FUNCTION)) return functionDeclaration();
        if (match(TokenType.CLASS)) return classDeclaration();
        if (match(TokenType.IMPORT)) return importStatement();
        if (match(TokenType.EXPORT)) return exportStatement();
        return statement();
    }

    /** 解析变量声明（支持解构赋值） */
    private Stmt varDeclaration() {
        Token kind = previous();

        // 数组解构: let [a, b] = arr
        if (match(TokenType.LEFT_BRACKET)) {
            List<Stmt.DestructureTarget> targets = new ArrayList<>();
            if (!check(TokenType.RIGHT_BRACKET)) {
                do {
                    Token name = consume(TokenType.IDENTIFIER, "期望变量名");
                    Expr defaultValue = null;
                    if (match(TokenType.EQUAL)) {
                        defaultValue = assignment();
                    }
                    targets.add(new Stmt.DestructureTarget(name, name, defaultValue));
                } while (match(TokenType.COMMA));
            }
            consume(TokenType.RIGHT_BRACKET, "期望 ']'");
            consume(TokenType.EQUAL, "解构赋值需要初始化");
            Expr initializer = expression();
            consume(TokenType.SEMICOLON, "期望 ';'");
            return new Stmt.DestructuringDecl(kind, targets, initializer, true);
        }

        // 对象解构: let {a, b: c} = obj
        if (match(TokenType.LEFT_BRACE)) {
            List<Stmt.DestructureTarget> targets = new ArrayList<>();
            if (!check(TokenType.RIGHT_BRACE)) {
                do {
                    Token key = consume(TokenType.IDENTIFIER, "期望属性名");
                    Token alias = key;
                    if (match(TokenType.COLON)) {
                        alias = consume(TokenType.IDENTIFIER, "期望别名");
                    }
                    Expr defaultValue = null;
                    if (match(TokenType.EQUAL)) {
                        defaultValue = assignment();
                    }
                    targets.add(new Stmt.DestructureTarget(key, alias, defaultValue));
                } while (match(TokenType.COMMA));
            }
            consume(TokenType.RIGHT_BRACE, "期望 '}'");
            consume(TokenType.EQUAL, "解构赋值需要初始化");
            Expr initializer = expression();
            consume(TokenType.SEMICOLON, "期望 ';'");
            return new Stmt.DestructuringDecl(kind, targets, initializer, false);
        }

        // 普通变量声明
        Token name = consume(TokenType.IDENTIFIER, "期望变量名");
        Expr initializer = null;
        if (match(TokenType.EQUAL)) {
            initializer = expression();
        }
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.VarDeclaration(name, kind, initializer);
    }

    /** 解析函数声明 */
    private Stmt functionDeclaration() {
        Token name = consume(TokenType.IDENTIFIER, "期望函数名");
        consume(TokenType.LEFT_PAREN, "期望 '('");
        List<Expr.Param> params = parameterList();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        consume(TokenType.LEFT_BRACE, "期望 '{'");
        List<Stmt> body = blockBody();
        return new Stmt.FunctionDecl(name, params, body);
    }

    /** 解析 class 声明 */
    private Stmt classDeclaration() {
        Token name = consume(TokenType.IDENTIFIER, "期望类名");
        Expr superclass = null;
        if (match(TokenType.EXTENDS)) {
            Token superName = consume(TokenType.IDENTIFIER, "期望父类名");
            superclass = new Expr.Identifier(superName);
        }
        consume(TokenType.LEFT_BRACE, "期望 '{'");
        List<Stmt.FunctionDecl> methods = new ArrayList<>();
        while (!check(TokenType.RIGHT_BRACE) && !isAtEnd()) {
            methods.add(classMethod());
        }
        consume(TokenType.RIGHT_BRACE, "期望 '}'");
        return new Stmt.ClassDecl(name, superclass, methods);
    }

    /** 解析类方法 */
    private Stmt.FunctionDecl classMethod() {
        Token name = consume(TokenType.IDENTIFIER, "期望方法名");
        consume(TokenType.LEFT_PAREN, "期望 '('");
        List<Expr.Param> params = parameterList();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        consume(TokenType.LEFT_BRACE, "期望 '{'");
        List<Stmt> body = blockBody();
        return new Stmt.FunctionDecl(name, params, body);
    }

    /** 解析 import 语句 */
    private Stmt importStatement() {
        List<Stmt.ImportSpecifier> specifiers = new ArrayList<>();
        if (match(TokenType.LEFT_BRACE)) {
            do {
                Token imported = consume(TokenType.IDENTIFIER, "期望导入名");
                Token local = imported;
                if (match(TokenType.AS)) {
                    local = consume(TokenType.IDENTIFIER, "期望别名");
                }
                specifiers.add(new Stmt.ImportSpecifier(imported, local));
            } while (match(TokenType.COMMA));
            consume(TokenType.RIGHT_BRACE, "期望 '}'");
        } else {
            Token name = consume(TokenType.IDENTIFIER, "期望默认导入名");
            specifiers.add(new Stmt.ImportSpecifier(name, name));
        }
        consume(TokenType.FROM, "期望 'from'");
        Token source = consume(TokenType.STRING, "期望模块路径字符串");
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.ImportStmt(specifiers, source);
    }

    /** 解析 export 语句 */
    private Stmt exportStatement() {
        Stmt decl = declaration();
        return new Stmt.ExportStmt(decl);
    }

    /** 解析语句 */
    private Stmt statement() {
        if (match(TokenType.LEFT_BRACE)) return new Stmt.Block(blockBody());
        if (match(TokenType.IF)) return ifStatement();
        if (match(TokenType.WHILE)) return whileStatement();
        if (match(TokenType.DO)) return doWhileStatement();
        if (match(TokenType.FOR)) return forStatement();
        if (match(TokenType.RETURN)) return returnStatement();
        if (match(TokenType.BREAK)) return breakStatement();
        if (match(TokenType.CONTINUE)) return continueStatement();
        if (match(TokenType.SWITCH)) return switchStatement();
        if (match(TokenType.THROW)) return throwStatement();
        if (match(TokenType.TRY)) return tryCatchStatement();
        return expressionStatement();
    }

    /** 解析块体（不含花括号） */
    private List<Stmt> blockBody() {
        List<Stmt> statements = new ArrayList<>();
        while (!check(TokenType.RIGHT_BRACE) && !isAtEnd()) {
            statements.add(declaration());
        }
        consume(TokenType.RIGHT_BRACE, "期望 '}'");
        return statements;
    }

    /** 解析 if 语句 */
    private Stmt ifStatement() {
        consume(TokenType.LEFT_PAREN, "期望 '('");
        Expr condition = expression();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        Stmt thenBranch = statement();
        Stmt elseBranch = null;
        if (match(TokenType.ELSE)) {
            elseBranch = statement();
        }
        return new Stmt.IfStmt(condition, thenBranch, elseBranch);
    }

    /** 解析 while 语句 */
    private Stmt whileStatement() {
        consume(TokenType.LEFT_PAREN, "期望 '('");
        Expr condition = expression();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        Stmt body = statement();
        return new Stmt.WhileStmt(condition, body);
    }

    /** 解析 do-while 语句 */
    private Stmt doWhileStatement() {
        Stmt body = statement();
        consume(TokenType.WHILE, "期望 'while'");
        consume(TokenType.LEFT_PAREN, "期望 '('");
        Expr condition = expression();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.DoWhileStmt(body, condition);
    }

    /** 解析 for 语句（含 for-in / for-of） */
    private Stmt forStatement() {
        consume(TokenType.LEFT_PAREN, "期望 '('");

        if (match(TokenType.VAR, TokenType.LET, TokenType.CONST)) {
            Token kind = previous();
            Token name = consume(TokenType.IDENTIFIER, "期望变量名");
            if (match(TokenType.IN)) {
                Expr iterable = expression();
                consume(TokenType.RIGHT_PAREN, "期望 ')'");
                Stmt body = statement();
                return new Stmt.ForInStmt(name, iterable, body);
            }
            if (match(TokenType.OF)) {
                Expr iterable = expression();
                consume(TokenType.RIGHT_PAREN, "期望 ')'");
                Stmt body = statement();
                return new Stmt.ForOfStmt(name, iterable, body);
            }
            Expr initializer = null;
            if (match(TokenType.EQUAL)) {
                initializer = expression();
            }
            Stmt init = new Stmt.VarDeclaration(name, kind, initializer);
            return finishForStatement(init);
        }

        Stmt init = null;
        if (!check(TokenType.SEMICOLON)) {
            init = new Stmt.ExpressionStmt(expression());
        }
        return finishForStatement(init);
    }

    /** 完成普通 for 语句的解析（从分号开始） */
    private Stmt finishForStatement(Stmt init) {
        consume(TokenType.SEMICOLON, "期望 ';'");
        Expr condition = null;
        if (!check(TokenType.SEMICOLON)) {
            condition = expression();
        }
        consume(TokenType.SEMICOLON, "期望 ';'");
        Expr increment = null;
        if (!check(TokenType.RIGHT_PAREN)) {
            increment = expression();
        }
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        Stmt body = statement();
        return new Stmt.ForStmt(init, condition, increment, body);
    }

    /** 解析 return 语句 */
    private Stmt returnStatement() {
        Token keyword = previous();
        Expr value = null;
        if (!check(TokenType.SEMICOLON)) {
            value = expression();
        }
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.ReturnStmt(keyword, value);
    }

    /** 解析 break 语句 */
    private Stmt breakStatement() {
        Token keyword = previous();
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.BreakStmt(keyword);
    }

    /** 解析 continue 语句 */
    private Stmt continueStatement() {
        Token keyword = previous();
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.ContinueStmt(keyword);
    }

    /** 解析 switch 语句 */
    private Stmt switchStatement() {
        consume(TokenType.LEFT_PAREN, "期望 '('");
        Expr subject = expression();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        consume(TokenType.LEFT_BRACE, "期望 '{'");

        List<Stmt.CaseClause> cases = new ArrayList<>();
        while (!check(TokenType.RIGHT_BRACE) && !isAtEnd()) {
            Expr value = null;
            if (match(TokenType.CASE)) {
                value = expression();
                consume(TokenType.COLON, "期望 ':'");
            } else {
                consume(TokenType.DEFAULT, "期望 'case' 或 'default'");
                consume(TokenType.COLON, "期望 ':'");
            }
            List<Stmt> body = new ArrayList<>();
            while (!check(TokenType.CASE) && !check(TokenType.DEFAULT) && !check(TokenType.RIGHT_BRACE) && !isAtEnd()) {
                body.add(declaration());
            }
            cases.add(new Stmt.CaseClause(value, body));
        }
        consume(TokenType.RIGHT_BRACE, "期望 '}'");
        return new Stmt.SwitchStmt(subject, cases);
    }

    /** 解析 throw 语句 */
    private Stmt throwStatement() {
        Expr value = expression();
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.ThrowStmt(value);
    }

    /** 解析 try-catch-finally 语句 */
    private Stmt tryCatchStatement() {
        consume(TokenType.LEFT_BRACE, "期望 '{'");
        List<Stmt> tryBlock = blockBody();

        Token param = null;
        List<Stmt> catchBlock = null;
        if (match(TokenType.CATCH)) {
            if (match(TokenType.LEFT_PAREN)) {
                param = consume(TokenType.IDENTIFIER, "期望异常参数名");
                consume(TokenType.RIGHT_PAREN, "期望 ')'");
            }
            consume(TokenType.LEFT_BRACE, "期望 '{'");
            catchBlock = blockBody();
        }

        List<Stmt> finallyBlock = null;
        if (match(TokenType.FINALLY)) {
            consume(TokenType.LEFT_BRACE, "期望 '{'");
            finallyBlock = blockBody();
        }

        if (catchBlock == null && finallyBlock == null) {
            throw new ParserException("try 语句需要 catch 或 finally", previous());
        }
        return new Stmt.TryCatchStmt(tryBlock, param, catchBlock, finallyBlock);
    }

    /** 解析表达式语句 */
    private Stmt expressionStatement() {
        Expr expr = expression();
        consume(TokenType.SEMICOLON, "期望 ';'");
        return new Stmt.ExpressionStmt(expr);
    }

    // ==================== 表达式解析（按优先级从低到高） ====================

    /** 顶层表达式入口 */
    private Expr expression() {
        return assignment();
    }

    /** 赋值表达式 */
    private Expr assignment() {
        Expr expr = ternary();

        if (match(TokenType.EQUAL)) {
            Expr value = assignment();
            if (expr instanceof Expr.Identifier id) {
                return new Expr.Assign(id.name(), value);
            } else if (expr instanceof Expr.Get get) {
                return new Expr.Set(get.object(), get.name(), value);
            } else if (expr instanceof Expr.IndexGet indexGet) {
                return new Expr.IndexSet(indexGet.object(), indexGet.index(), value);
            }
            throw new ParserException("无效的赋值目标", previous());
        }

        // 复合赋值 +=, -=, *=, /=, %=
        if (match(TokenType.PLUS_EQUAL, TokenType.MINUS_EQUAL, TokenType.STAR_EQUAL,
                TokenType.SLASH_EQUAL, TokenType.PERCENT_EQUAL)) {
            Token operator = previous();
            Expr value = assignment();
            if (expr instanceof Expr.Identifier id) {
                return new Expr.CompoundAssign(id.name(), operator, value);
            }
            throw new ParserException("无效的复合赋值目标", operator);
        }

        return expr;
    }

    /** 三元表达式 */
    private Expr ternary() {
        Expr expr = or();
        if (match(TokenType.QUESTION)) {
            Expr thenBranch = ternary();
            consume(TokenType.COLON, "期望 ':'");
            Expr elseBranch = ternary();
            return new Expr.Ternary(expr, thenBranch, elseBranch);
        }
        return expr;
    }

    /** 逻辑或 */
    private Expr or() {
        Expr expr = and();
        while (match(TokenType.PIPE_PIPE)) {
            Token operator = previous();
            Expr right = and();
            expr = new Expr.Logical(expr, operator, right);
        }
        return expr;
    }

    /** 逻辑与 */
    private Expr and() {
        Expr expr = bitwiseOr();
        while (match(TokenType.AMPERSAND_AMPERSAND)) {
            Token operator = previous();
            Expr right = bitwiseOr();
            expr = new Expr.Logical(expr, operator, right);
        }
        return expr;
    }

    /** 按位或 */
    private Expr bitwiseOr() {
        Expr expr = bitwiseXor();
        while (match(TokenType.PIPE)) {
            Token operator = previous();
            Expr right = bitwiseXor();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 按位异或 */
    private Expr bitwiseXor() {
        Expr expr = bitwiseAnd();
        while (match(TokenType.CARET)) {
            Token operator = previous();
            Expr right = bitwiseAnd();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 按位与 */
    private Expr bitwiseAnd() {
        Expr expr = equality();
        while (match(TokenType.AMPERSAND)) {
            Token operator = previous();
            Expr right = equality();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 相等比较 */
    private Expr equality() {
        Expr expr = comparison();
        while (match(TokenType.EQUAL_EQUAL, TokenType.BANG_EQUAL)) {
            Token operator = previous();
            Expr right = comparison();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 关系比较 */
    private Expr comparison() {
        Expr expr = shift();
        while (match(TokenType.LESS, TokenType.LESS_EQUAL, TokenType.GREATER,
                TokenType.GREATER_EQUAL, TokenType.INSTANCEOF, TokenType.IN)) {
            Token operator = previous();
            Expr right = shift();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 位移运算 */
    private Expr shift() {
        Expr expr = addition();
        while (match(TokenType.LESS_LESS, TokenType.GREATER_GREATER, TokenType.GREATER_GREATER_GREATER)) {
            Token operator = previous();
            Expr right = addition();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 加减运算 */
    private Expr addition() {
        Expr expr = multiplication();
        while (match(TokenType.PLUS, TokenType.MINUS)) {
            Token operator = previous();
            Expr right = multiplication();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 乘除取模运算 */
    private Expr multiplication() {
        Expr expr = unary();
        while (match(TokenType.STAR, TokenType.SLASH, TokenType.PERCENT)) {
            Token operator = previous();
            Expr right = unary();
            expr = new Expr.Binary(expr, operator, right);
        }
        return expr;
    }

    /** 一元运算 */
    private Expr unary() {
        if (match(TokenType.BANG, TokenType.MINUS, TokenType.TILDE)) {
            Token operator = previous();
            Expr operand = unary();
            return new Expr.Unary(operator, operand);
        }
        if (match(TokenType.PLUS_PLUS, TokenType.MINUS_MINUS)) {
            Token operator = previous();
            Expr operand = unary();
            return new Expr.UpdateExpr(operator, operand, true);
        }
        if (match(TokenType.TYPEOF)) return new Expr.TypeofExpr(unary());
        if (match(TokenType.VOID)) return new Expr.VoidExpr(unary());
        if (match(TokenType.DELETE)) return new Expr.DeleteExpr(unary());
        if (match(TokenType.NEW)) return newExpression();
        if (match(TokenType.DOT_DOT_DOT)) return new Expr.SpreadExpr(unary());

        return postfix();
    }

    /** new 表达式 */
    private Expr newExpression() {
        Expr callee = primary();
        while (match(TokenType.DOT)) {
            Token name = consume(TokenType.IDENTIFIER, "期望属性名");
            callee = new Expr.Get(callee, name);
        }
        List<Expr> arguments = new ArrayList<>();
        if (match(TokenType.LEFT_PAREN)) {
            arguments = argumentList();
            consume(TokenType.RIGHT_PAREN, "期望 ')'");
        }
        return new Expr.NewExpr(callee, arguments);
    }

    /** 后缀运算 */
    private Expr postfix() {
        Expr expr = call();
        if (match(TokenType.PLUS_PLUS, TokenType.MINUS_MINUS)) {
            Token operator = previous();
            return new Expr.UpdateExpr(operator, expr, false);
        }
        return expr;
    }

    /** 函数调用和属性访问 */
    private Expr call() {
        Expr expr = primary();
        while (true) {
            if (match(TokenType.LEFT_PAREN)) {
                List<Expr> args = argumentList();
                Token paren = consume(TokenType.RIGHT_PAREN, "期望 ')'");
                expr = new Expr.Call(expr, paren, args);
            } else if (match(TokenType.DOT)) {
                Token name = consume(TokenType.IDENTIFIER, "期望属性名");
                expr = new Expr.Get(expr, name);
            } else if (match(TokenType.LEFT_BRACKET)) {
                Expr index = expression();
                consume(TokenType.RIGHT_BRACKET, "期望 ']'");
                expr = new Expr.IndexGet(expr, index);
            } else {
                break;
            }
        }
        return expr;
    }

    /** 基本表达式 */
    private Expr primary() {
        if (match(TokenType.NUMBER)) return new Expr.Literal(previous().literal());
        if (match(TokenType.STRING)) return new Expr.Literal(previous().literal());

        // 纯模板字符串（无插值）
        if (match(TokenType.TEMPLATE_STRING)) {
            String text = (String) previous().literal();
            return new Expr.TemplateLiteral(List.of(text), List.of());
        }
        // 模板字符串插值
        if (match(TokenType.TEMPLATE_HEAD)) {
            return parseTemplateLiteral();
        }

        if (match(TokenType.TRUE)) return new Expr.Literal(true);
        if (match(TokenType.FALSE)) return new Expr.Literal(false);
        if (match(TokenType.NULL)) return new Expr.Literal(null);
        if (match(TokenType.UNDEFINED)) return new Expr.Literal(null);
        if (match(TokenType.THIS)) return new Expr.ThisExpr(previous());

        // super: super() 或 super.method()
        if (match(TokenType.SUPER)) {
            Token keyword = previous();
            if (match(TokenType.DOT)) {
                Token method = consume(TokenType.IDENTIFIER, "期望方法名");
                return new Expr.SuperExpr(keyword, method);
            }
            // super() — 调用父类构造器，method 为 null
            return new Expr.SuperExpr(keyword, null);
        }

        if (match(TokenType.IDENTIFIER)) {
            Token name = previous();
            // 单参数箭头函数: x => expr
            if (match(TokenType.ARROW)) {
                return arrowFunction(List.of(new Expr.Param(name, null, false)));
            }
            return new Expr.Identifier(name);
        }
        if (match(TokenType.LEFT_PAREN)) {
            return groupingOrArrow();
        }
        if (match(TokenType.LEFT_BRACKET)) return arrayLiteral();
        if (match(TokenType.LEFT_BRACE)) return objectLiteral();
        if (match(TokenType.FUNCTION)) return functionExpression();

        throw new ParserException("期望表达式，但遇到 '" + peek().lexeme() + "'", peek());
    }

    /** 解析模板字符串插值表达式 */
    private Expr parseTemplateLiteral() {
        List<String> strings = new ArrayList<>();
        List<Expr> expressions = new ArrayList<>();
        strings.add((String) previous().literal());

        // 解析插值表达式
        expressions.add(expression());

        // 继续解析中间部分和尾部
        while (match(TokenType.TEMPLATE_MIDDLE)) {
            strings.add((String) previous().literal());
            expressions.add(expression());
        }

        // 消耗尾部
        consume(TokenType.TEMPLATE_TAIL, "期望模板字符串结尾");
        strings.add((String) previous().literal());

        return new Expr.TemplateLiteral(strings, expressions);
    }

    /** 解析括号分组或箭头函数 */
    private Expr groupingOrArrow() {
        // 空括号 => 无参箭头函数: () => ...
        if (match(TokenType.RIGHT_PAREN)) {
            consume(TokenType.ARROW, "期望 '=>'");
            return arrowFunction(List.of());
        }

        int saved = current;
        // 尝试解析为参数列表（支持默认值和 rest）
        try {
            List<Expr.Param> params = new ArrayList<>();
            if (match(TokenType.DOT_DOT_DOT)) {
                Token restName = consume(TokenType.IDENTIFIER, "期望参数名");
                params.add(new Expr.Param(restName, null, true));
            } else {
                Token firstName = consume(TokenType.IDENTIFIER, "");
                Expr defaultVal = null;
                if (match(TokenType.EQUAL)) {
                    defaultVal = assignment();
                }
                params.add(new Expr.Param(firstName, defaultVal, false));
                while (match(TokenType.COMMA)) {
                    if (match(TokenType.DOT_DOT_DOT)) {
                        Token restName = consume(TokenType.IDENTIFIER, "期望参数名");
                        params.add(new Expr.Param(restName, null, true));
                        break;
                    }
                    Token paramName = consume(TokenType.IDENTIFIER, "");
                    Expr defVal = null;
                    if (match(TokenType.EQUAL)) {
                        defVal = assignment();
                    }
                    params.add(new Expr.Param(paramName, defVal, false));
                }
            }
            if (match(TokenType.RIGHT_PAREN) && match(TokenType.ARROW)) {
                return arrowFunction(params);
            }
        } catch (ParserException ignored) {
            // 不是箭头函数参数列表，回溯
        }

        // 回溯，当作普通括号分组
        current = saved;
        Expr expr = expression();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        return new Expr.Grouping(expr);
    }

    /** 解析箭头函数体 */
    private Expr arrowFunction(List<Expr.Param> params) {
        List<Stmt> body;
        if (match(TokenType.LEFT_BRACE)) {
            body = blockBody();
        } else {
            Expr expr = assignment();
            body = List.of(new Stmt.ReturnStmt(previous(), expr));
        }
        return new Expr.FunctionExpr(null, params, body);
    }

    /** 解析 function 表达式 */
    private Expr functionExpression() {
        Token name = null;
        if (check(TokenType.IDENTIFIER)) {
            name = advance();
        }
        consume(TokenType.LEFT_PAREN, "期望 '('");
        List<Expr.Param> params = parameterList();
        consume(TokenType.RIGHT_PAREN, "期望 ')'");
        consume(TokenType.LEFT_BRACE, "期望 '{'");
        List<Stmt> body = blockBody();
        return new Expr.FunctionExpr(name, params, body);
    }

    /** 解析数组字面量 */
    private Expr arrayLiteral() {
        List<Expr> elements = new ArrayList<>();
        if (!check(TokenType.RIGHT_BRACKET)) {
            do {
                elements.add(expression());
            } while (match(TokenType.COMMA));
        }
        consume(TokenType.RIGHT_BRACKET, "期望 ']'");
        return new Expr.ArrayLiteral(elements);
    }

    /** 解析对象字面量 */
    private Expr objectLiteral() {
        List<Expr.Property> properties = new ArrayList<>();
        if (!check(TokenType.RIGHT_BRACE)) {
            do {
                boolean computed = false;
                Token key;
                if (match(TokenType.LEFT_BRACKET)) {
                    computed = true;
                    Expr keyExpr = expression();
                    consume(TokenType.RIGHT_BRACKET, "期望 ']'");
                    consume(TokenType.COLON, "期望 ':'");
                    Expr value = assignment();
                    key = new Token(TokenType.IDENTIFIER, "[computed]", peek().line(), peek().column());
                    properties.add(new Expr.Property(key, value, true));
                    continue;
                }

                if (check(TokenType.IDENTIFIER) || check(TokenType.STRING) || check(TokenType.NUMBER)) {
                    key = advance();
                } else {
                    throw new ParserException("期望属性名", peek());
                }

                if (match(TokenType.COLON)) {
                    Expr value = assignment();
                    properties.add(new Expr.Property(key, value, false));
                } else {
                    properties.add(new Expr.Property(key, new Expr.Identifier(key), false));
                }
            } while (match(TokenType.COMMA));
        }
        consume(TokenType.RIGHT_BRACE, "期望 '}'");
        return new Expr.ObjectLiteral(properties);
    }

    // ==================== 辅助方法 ====================

    /** 解析参数列表（支持默认值和 rest 参数） */
    private List<Expr.Param> parameterList() {
        List<Expr.Param> params = new ArrayList<>();
        if (!check(TokenType.RIGHT_PAREN)) {
            do {
                // rest 参数: ...args
                if (match(TokenType.DOT_DOT_DOT)) {
                    Token restName = consume(TokenType.IDENTIFIER, "期望 rest 参数名");
                    params.add(new Expr.Param(restName, null, true));
                    break; // rest 必须是最后一个参数
                }
                Token paramName = consume(TokenType.IDENTIFIER, "期望参数名");
                Expr defaultValue = null;
                // 默认参数: name = expr
                if (match(TokenType.EQUAL)) {
                    defaultValue = assignment();
                }
                params.add(new Expr.Param(paramName, defaultValue, false));
            } while (match(TokenType.COMMA));
        }
        return params;
    }

    /** 解析实参列表 */
    private List<Expr> argumentList() {
        List<Expr> args = new ArrayList<>();
        if (!check(TokenType.RIGHT_PAREN)) {
            do {
                args.add(assignment());
            } while (match(TokenType.COMMA));
        }
        return args;
    }

    /** 匹配当前 Token 是否为指定类型之一，匹配则消耗并返回 true */
    private boolean match(TokenType... types) {
        for (TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }
        return false;
    }

    /** 检查当前 Token 类型（不消耗） */
    private boolean check(TokenType type) {
        if (isAtEnd()) return false;
        return peek().type() == type;
    }

    /** 消耗当前 Token 并返回 */
    private Token advance() {
        if (!isAtEnd()) current++;
        return previous();
    }

    /** 消耗指定类型的 Token，不匹配则抛异常 */
    private Token consume(TokenType type, String message) {
        if (check(type)) return advance();
        throw new ParserException(message + "，但遇到 '" + peek().lexeme() + "'", peek());
    }

    /** 查看当前 Token（不消耗） */
    private Token peek() {
        return tokens.get(current);
    }

    /** 获取上一个 Token */
    private Token previous() {
        return tokens.get(current - 1);
    }

    /** 是否已到 Token 序列末尾 */
    private boolean isAtEnd() {
        return peek().type() == TokenType.EOF;
    }
}
