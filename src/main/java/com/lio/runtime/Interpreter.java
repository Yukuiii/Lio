package com.lio.runtime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lio.ast.Expr;
import com.lio.ast.Stmt;
import com.lio.module.ModuleLoader;
import com.lio.token.TokenType;

import java.nio.file.Path;

/**
 * 树遍历解释器，递归遍历 AST 并执行代码
 */
public class Interpreter {

    /** 全局环境 */
    private final Environment globals = new Environment();
    /** 当前执行环境 */
    private Environment environment = globals;
    /** 标准输出通道 */
    private final LioOutputStream stdout;
    /** 标准错误通道 */
    private final LioOutputStream stderr;
    /** 模块加载器 */
    private ModuleLoader moduleLoader;
    /** 当前执行文件的目录（用于解析模块相对路径） */
    private Path currentDir;

    public Interpreter() {
        this(LioOutputStream.STDOUT, LioOutputStream.STDERR);
    }

    /** 通过依赖注入指定输出通道 */
    public Interpreter(LioOutputStream stdout, LioOutputStream stderr) {
        this.stdout = stdout;
        this.stderr = stderr;
        defineBuiltins();
    }

    /** 注册内置函数和对象 */
    private void defineBuiltins() {
        // 构建打印内置函数（console.log 和 print 共用）
        LioCallable printFn = nativePrintFn("print", stdout);

        // console 对象 — 使用 Map 模拟
        Map<String, Object> console = new HashMap<>();
        console.put("log", nativePrintFn("log", stdout));
        console.put("error", nativePrintFn("error", stderr));
        console.put("warn", nativePrintFn("warn", stderr));
        globals.define("console", console);

        // print — 全局打印函数
        globals.define("print", printFn);

        // parseInt
        globals.define("parseInt", new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                if (arguments.isEmpty()) return Double.NaN;
                try {
                    return (double) Integer.parseInt(stringify(arguments.getFirst()));
                } catch (NumberFormatException e) {
                    return Double.NaN;
                }
            }
            @Override
            public int arity() { return 1; }
            @Override
            public String toString() { return "<native function parseInt>"; }
        });

        // parseFloat
        globals.define("parseFloat", new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                if (arguments.isEmpty()) return Double.NaN;
                try {
                    return Double.parseDouble(stringify(arguments.getFirst()));
                } catch (NumberFormatException e) {
                    return Double.NaN;
                }
            }
            @Override
            public int arity() { return 1; }
            @Override
            public String toString() { return "<native function parseFloat>"; }
        });

        // Math 对象
        Map<String, Object> math = new HashMap<>();
        math.put("floor", (LioCallable) nativeMathFn(args -> Math.floor(toNumber(args.getFirst()))));
        math.put("ceil", (LioCallable) nativeMathFn(args -> Math.ceil(toNumber(args.getFirst()))));
        math.put("round", (LioCallable) nativeMathFn(args -> (double) Math.round(toNumber(args.getFirst()))));
        math.put("abs", (LioCallable) nativeMathFn(args -> Math.abs(toNumber(args.getFirst()))));
        math.put("sqrt", (LioCallable) nativeMathFn(args -> Math.sqrt(toNumber(args.getFirst()))));
        math.put("pow", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return Math.pow(toNumber(arguments.get(0)), toNumber(arguments.get(1)));
            }
            @Override
            public int arity() { return 2; }
        });
        math.put("random", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return Math.random();
            }
            @Override
            public int arity() { return 0; }
        });
        math.put("PI", Math.PI);
        math.put("E", Math.E);
        globals.define("Math", math);
    }

    /** 创建打印内置函数，通过底层通道输出 */
    private LioCallable nativePrintFn(String name, LioOutputStream output) {
        return new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arguments.size(); i++) {
                    if (i > 0) sb.append(" ");
                    sb.append(stringify(arguments.get(i)));
                }
                output.writeln(sb.toString());
                return null;
            }
            @Override
            public int arity() { return -1; }
            @Override
            public String toString() { return "<native function " + name + ">"; }
        };
    }

    /** 创建单参数数学内置函数的简便方法 */
    private LioCallable nativeMathFn(java.util.function.Function<List<Object>, Double> fn) {
        return new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return fn.apply(arguments);
            }
            @Override
            public int arity() { return 1; }
        };
    }

    // ==================== 执行入口 ====================

    /** 执行语句列表 */
    public void interpret(List<Stmt> statements) {
        for (Stmt stmt : statements) {
            execute(stmt);
        }
    }

    /** REPL 模式执行：若最后一条语句是表达式语句，返回其求值结果 */
    public Object interpretRepl(List<Stmt> statements) {
        Object lastValue = null;
        for (int i = 0; i < statements.size(); i++) {
            Stmt stmt = statements.get(i);
            if (i == statements.size() - 1 && stmt instanceof Stmt.ExpressionStmt exprStmt) {
                lastValue = evaluate(exprStmt.expression());
            } else {
                execute(stmt);
            }
        }
        return lastValue;
    }

    /** 在指定环境下执行块 */
    public void executeBlock(List<Stmt> statements, Environment env) {
        Environment previous = this.environment;
        try {
            this.environment = env;
            for (Stmt stmt : statements) {
                execute(stmt);
            }
        } finally {
            this.environment = previous;
        }
    }

    // ==================== 语句执行 ====================

    /** 执行单条语句 */
    private void execute(Stmt stmt) {
        switch (stmt) {
            case Stmt.ExpressionStmt s -> evaluate(s.expression());
            case Stmt.VarDeclaration s -> executeVarDecl(s);
            case Stmt.Block s -> executeBlock(s.statements(), new Environment(environment));
            case Stmt.IfStmt s -> executeIf(s);
            case Stmt.WhileStmt s -> executeWhile(s);
            case Stmt.DoWhileStmt s -> executeDoWhile(s);
            case Stmt.ForStmt s -> executeFor(s);
            case Stmt.ForInStmt s -> executeForIn(s);
            case Stmt.ForOfStmt s -> executeForOf(s);
            case Stmt.FunctionDecl s -> executeFunctionDecl(s);
            case Stmt.ReturnStmt s -> throw new ReturnException(s.value() != null ? evaluate(s.value()) : null);
            case Stmt.ClassDecl s -> executeClassDecl(s);
            case Stmt.BreakStmt s -> throw new BreakException();
            case Stmt.ContinueStmt s -> throw new ContinueException();
            case Stmt.SwitchStmt s -> executeSwitch(s);
            case Stmt.ThrowStmt s -> throw new RuntimeException(stringify(evaluate(s.value())));
            case Stmt.TryCatchStmt s -> executeTryCatch(s);
            case Stmt.ImportStmt s -> executeImport(s);
            case Stmt.ExportStmt s -> execute(s.declaration()); // export 直接执行声明
        }
    }

    /** 执行变量声明 */
    private void executeVarDecl(Stmt.VarDeclaration s) {
        Object value = s.initializer() != null ? evaluate(s.initializer()) : null;
        environment.define(s.name().lexeme(), value);
    }

    /** 执行 if 语句 */
    private void executeIf(Stmt.IfStmt s) {
        if (isTruthy(evaluate(s.condition()))) {
            execute(s.thenBranch());
        } else if (s.elseBranch() != null) {
            execute(s.elseBranch());
        }
    }

    /** 执行 while 循环 */
    private void executeWhile(Stmt.WhileStmt s) {
        while (isTruthy(evaluate(s.condition()))) {
            try {
                execute(s.body());
            } catch (BreakException e) {
                break;
            } catch (ContinueException e) {
                // 继续下一次迭代
            }
        }
    }

    /** 执行 do-while 循环 */
    private void executeDoWhile(Stmt.DoWhileStmt s) {
        do {
            try {
                execute(s.body());
            } catch (BreakException e) {
                return;
            } catch (ContinueException e) {
                // 继续下一次迭代
            }
        } while (isTruthy(evaluate(s.condition())));
    }

    /** 执行 for 循环 */
    private void executeFor(Stmt.ForStmt s) {
        Environment forEnv = new Environment(environment);
        Environment previous = this.environment;
        try {
            this.environment = forEnv;
            if (s.init() != null) execute(s.init());
            while (s.condition() == null || isTruthy(evaluate(s.condition()))) {
                try {
                    execute(s.body());
                } catch (BreakException e) {
                    return;
                } catch (ContinueException e) {
                    // 继续执行 increment
                }
                if (s.increment() != null) evaluate(s.increment());
            }
        } finally {
            this.environment = previous;
        }
    }

    /** 执行 for-in 循环（遍历对象属性名） */
    @SuppressWarnings("unchecked")
    private void executeForIn(Stmt.ForInStmt s) {
        Object iterable = evaluate(s.iterable());
        if (iterable instanceof Map<?, ?> map) {
            for (Object key : map.keySet()) {
                Environment loopEnv = new Environment(environment);
                loopEnv.define(s.name().lexeme(), stringify(key));
                try {
                    executeBlock(List.of(s.body()), loopEnv);
                } catch (BreakException e) {
                    return;
                } catch (ContinueException e) {
                    // 继续
                }
            }
        } else if (iterable instanceof LioInstance instance) {
            // 遍历实例的 fields 不暴露，简化处理
        }
    }

    /** 执行 for-of 循环（遍历数组元素） */
    private void executeForOf(Stmt.ForOfStmt s) {
        Object iterable = evaluate(s.iterable());
        if (iterable instanceof LioArray arr) {
            for (Object elem : arr.getElements()) {
                Environment loopEnv = new Environment(environment);
                loopEnv.define(s.name().lexeme(), elem);
                try {
                    executeBlock(List.of(s.body()), loopEnv);
                } catch (BreakException e) {
                    return;
                } catch (ContinueException e) {
                    // 继续
                }
            }
        }
    }

    /** 执行函数声明 */
    private void executeFunctionDecl(Stmt.FunctionDecl s) {
        LioFunction fn = new LioFunction(s.name().lexeme(), s.params(), s.body(), environment);
        environment.define(s.name().lexeme(), fn);
    }

    /** 执行 class 声明 */
    private void executeClassDecl(Stmt.ClassDecl s) {
        LioClass superclass = null;
        if (s.superclass() != null) {
            Object sc = evaluate(s.superclass());
            if (!(sc instanceof LioClass)) {
                throw new RuntimeException("父类必须是一个类");
            }
            superclass = (LioClass) sc;
        }
        Map<String, LioFunction> methods = new HashMap<>();
        for (Stmt.FunctionDecl method : s.methods()) {
            LioFunction fn = new LioFunction(method.name().lexeme(), method.params(), method.body(), environment);
            methods.put(method.name().lexeme(), fn);
        }
        LioClass lioClass = new LioClass(s.name().lexeme(), superclass, methods);
        environment.define(s.name().lexeme(), lioClass);
    }

    /** 执行 switch 语句 */
    private void executeSwitch(Stmt.SwitchStmt s) {
        Object subject = evaluate(s.subject());
        boolean matched = false;
        for (Stmt.CaseClause clause : s.cases()) {
            if (!matched && clause.value() != null) {
                Object caseValue = evaluate(clause.value());
                if (isEqual(subject, caseValue)) {
                    matched = true;
                }
            }
            // default 子句 (value == null) 在未匹配时兜底
            if (!matched && clause.value() == null) {
                matched = true;
            }
            if (matched) {
                try {
                    for (Stmt bodyStmt : clause.body()) {
                        execute(bodyStmt);
                    }
                } catch (BreakException e) {
                    return;
                }
            }
        }
    }

    /** 执行 try-catch-finally */
    private void executeTryCatch(Stmt.TryCatchStmt s) {
        try {
            executeBlock(s.tryBlock(), new Environment(environment));
        } catch (RuntimeException e) {
            if (s.catchBlock() != null) {
                Environment catchEnv = new Environment(environment);
                if (s.param() != null) {
                    catchEnv.define(s.param().lexeme(), e.getMessage());
                }
                executeBlock(s.catchBlock(), catchEnv);
            } else if (s.finallyBlock() == null) {
                throw e;
            }
        } finally {
            if (s.finallyBlock() != null) {
                executeBlock(s.finallyBlock(), new Environment(environment));
            }
        }
    }

    /** 执行 import 语句：加载模块并将导入的符号绑定到当前作用域 */
    private void executeImport(Stmt.ImportStmt s) {
        String modulePath = (String) s.source().literal();
        Map<String, Object> exports = getModuleLoader().loadModule(modulePath, currentDir);

        for (Stmt.ImportSpecifier spec : s.specifiers()) {
            String importedName = spec.imported().lexeme();
            String localName = spec.local().lexeme();
            if (!exports.containsKey(importedName)) {
                throw new RuntimeException("模块未导出符号: " + importedName);
            }
            environment.define(localName, exports.get(importedName));
        }
    }

    // ==================== 表达式求值 ====================

    /** 递归求值表达式 */
    @SuppressWarnings("unchecked")
    public Object evaluate(Expr expr) {
        return switch (expr) {
            case Expr.Literal e -> e.value();
            case Expr.Identifier e -> environment.get(e.name().lexeme());
            case Expr.Grouping e -> evaluate(e.expression());
            case Expr.Unary e -> evalUnary(e);
            case Expr.Binary e -> evalBinary(e);
            case Expr.Logical e -> evalLogical(e);
            case Expr.Ternary e -> isTruthy(evaluate(e.condition())) ? evaluate(e.thenBranch()) : evaluate(e.elseBranch());
            case Expr.Assign e -> evalAssign(e);
            case Expr.CompoundAssign e -> evalCompoundAssign(e);
            case Expr.Call e -> evalCall(e);
            case Expr.Get e -> evalGet(e);
            case Expr.Set e -> evalSet(e);
            case Expr.IndexGet e -> evalIndexGet(e);
            case Expr.IndexSet e -> evalIndexSet(e);
            case Expr.ArrayLiteral e -> evalArrayLiteral(e);
            case Expr.ObjectLiteral e -> evalObjectLiteral(e);
            case Expr.FunctionExpr e -> new LioFunction(
                    e.name() != null ? e.name().lexeme() : null, e.params(), e.body(), environment);
            case Expr.NewExpr e -> evalNew(e);
            case Expr.ThisExpr e -> environment.get("this");
            case Expr.UpdateExpr e -> evalUpdate(e);
            case Expr.TypeofExpr e -> typeofValue(evaluate(e.operand()));
            case Expr.DeleteExpr e -> null; // 简化实现
            case Expr.VoidExpr e -> { evaluate(e.operand()); yield null; }
            case Expr.SpreadExpr e -> evaluate(e.operand()); // 简化：直接求值
            case Expr.TemplateLiteral e -> e.value();
        };
    }

    /** 一元运算求值 */
    private Object evalUnary(Expr.Unary e) {
        Object operand = evaluate(e.operand());
        return switch (e.operator().type()) {
            case MINUS -> -toNumber(operand);
            case BANG -> !isTruthy(operand);
            case TILDE -> (double) (~(int) toNumber(operand));
            default -> throw new RuntimeException("未知的一元运算符: " + e.operator().lexeme());
        };
    }

    /** 二元运算求值 */
    private Object evalBinary(Expr.Binary e) {
        Object left = evaluate(e.left());
        Object right = evaluate(e.right());

        return switch (e.operator().type()) {
            // 算术运算（字符串拼接特殊处理）
            case PLUS -> {
                if (left instanceof String || right instanceof String) {
                    yield stringify(left) + stringify(right);
                }
                yield toNumber(left) + toNumber(right);
            }
            case MINUS -> toNumber(left) - toNumber(right);
            case STAR -> toNumber(left) * toNumber(right);
            case SLASH -> {
                double divisor = toNumber(right);
                if (divisor == 0) yield Double.NaN;
                yield toNumber(left) / divisor;
            }
            case PERCENT -> toNumber(left) % toNumber(right);

            // 比较运算
            case LESS -> toNumber(left) < toNumber(right);
            case LESS_EQUAL -> toNumber(left) <= toNumber(right);
            case GREATER -> toNumber(left) > toNumber(right);
            case GREATER_EQUAL -> toNumber(left) >= toNumber(right);
            case EQUAL_EQUAL -> isEqual(left, right);
            case BANG_EQUAL -> !isEqual(left, right);

            // 位运算
            case AMPERSAND -> (double) ((int) toNumber(left) & (int) toNumber(right));
            case PIPE -> (double) ((int) toNumber(left) | (int) toNumber(right));
            case CARET -> (double) ((int) toNumber(left) ^ (int) toNumber(right));
            case LESS_LESS -> (double) ((int) toNumber(left) << (int) toNumber(right));
            case GREATER_GREATER -> (double) ((int) toNumber(left) >> (int) toNumber(right));
            case GREATER_GREATER_GREATER -> (double) ((int) toNumber(left) >>> (int) toNumber(right));

            // instanceof
            case INSTANCEOF -> {
                if (right instanceof LioClass cls && left instanceof LioInstance inst) {
                    LioClass current = inst.getLioClass();
                    while (current != null) {
                        if (current == cls) yield true;
                        current = current.getSuperclass();
                    }
                }
                yield false;
            }

            default -> throw new RuntimeException("未知的二元运算符: " + e.operator().lexeme());
        };
    }

    /** 逻辑运算（短路求值） */
    private Object evalLogical(Expr.Logical e) {
        Object left = evaluate(e.left());
        if (e.operator().type() == TokenType.PIPE_PIPE) {
            return isTruthy(left) ? left : evaluate(e.right());
        }
        // &&
        return !isTruthy(left) ? left : evaluate(e.right());
    }

    /** 赋值求值 */
    private Object evalAssign(Expr.Assign e) {
        Object value = evaluate(e.value());
        environment.set(e.name().lexeme(), value);
        return value;
    }

    /** 复合赋值求值 */
    private Object evalCompoundAssign(Expr.CompoundAssign e) {
        Object current = environment.get(e.name().lexeme());
        Object right = evaluate(e.value());
        Object result = switch (e.operator().type()) {
            case PLUS_EQUAL -> {
                if (current instanceof String || right instanceof String) yield stringify(current) + stringify(right);
                yield toNumber(current) + toNumber(right);
            }
            case MINUS_EQUAL -> toNumber(current) - toNumber(right);
            case STAR_EQUAL -> toNumber(current) * toNumber(right);
            case SLASH_EQUAL -> toNumber(current) / toNumber(right);
            case PERCENT_EQUAL -> toNumber(current) % toNumber(right);
            default -> throw new RuntimeException("未知的复合赋值运算符");
        };
        environment.set(e.name().lexeme(), result);
        return result;
    }

    /** 函数调用求值 */
    @SuppressWarnings("unchecked")
    private Object evalCall(Expr.Call e) {
        Object callee = evaluate(e.callee());
        List<Object> args = new ArrayList<>();
        for (Expr arg : e.arguments()) {
            args.add(evaluate(arg));
        }

        // Map 属性调用（如 console.log）
        if (callee instanceof LioCallable callable) {
            if (callable.arity() != -1 && args.size() != callable.arity()) {
                throw new RuntimeException(
                        "期望 " + callable.arity() + " 个参数，但传入 " + args.size() + " 个");
            }
            return callable.call(this, args);
        }
        throw new RuntimeException("'" + stringify(callee) + "' 不可调用");
    }

    /** 属性访问求值 */
    @SuppressWarnings("unchecked")
    private Object evalGet(Expr.Get e) {
        Object object = evaluate(e.object());
        if (object instanceof LioInstance instance) {
            return instance.get(e.name().lexeme());
        }
        if (object instanceof Map<?, ?> map) {
            Object val = ((Map<String, Object>) map).get(e.name().lexeme());
            return val;
        }
        if (object instanceof LioArray arr) {
            // 数组属性: length, push, pop
            return arrayProperty(arr, e.name().lexeme());
        }
        if (object instanceof String str) {
            return stringProperty(str, e.name().lexeme());
        }
        throw new RuntimeException("无法在 " + stringify(object) + " 上访问属性 " + e.name().lexeme());
    }

    /** 属性赋值求值 */
    @SuppressWarnings("unchecked")
    private Object evalSet(Expr.Set e) {
        Object object = evaluate(e.object());
        Object value = evaluate(e.value());
        if (object instanceof LioInstance instance) {
            instance.set(e.name().lexeme(), value);
            return value;
        }
        if (object instanceof Map<?, ?> map) {
            ((Map<String, Object>) map).put(e.name().lexeme(), value);
            return value;
        }
        throw new RuntimeException("无法在 " + stringify(object) + " 上设置属性");
    }

    /** 下标访问求值 */
    @SuppressWarnings("unchecked")
    private Object evalIndexGet(Expr.IndexGet e) {
        Object object = evaluate(e.object());
        Object index = evaluate(e.index());
        if (object instanceof LioArray arr) {
            return arr.get((int) toNumber(index));
        }
        if (object instanceof Map<?, ?> map) {
            return ((Map<String, Object>) map).get(stringify(index));
        }
        if (object instanceof String str) {
            int i = (int) toNumber(index);
            if (i < 0 || i >= str.length()) return null;
            return String.valueOf(str.charAt(i));
        }
        throw new RuntimeException("无法对 " + stringify(object) + " 使用下标访问");
    }

    /** 下标赋值求值 */
    @SuppressWarnings("unchecked")
    private Object evalIndexSet(Expr.IndexSet e) {
        Object object = evaluate(e.object());
        Object index = evaluate(e.index());
        Object value = evaluate(e.value());
        if (object instanceof LioArray arr) {
            arr.set((int) toNumber(index), value);
            return value;
        }
        if (object instanceof Map<?, ?> map) {
            ((Map<String, Object>) map).put(stringify(index), value);
            return value;
        }
        throw new RuntimeException("无法对 " + stringify(object) + " 使用下标赋值");
    }

    /** 数组字面量求值 */
    private Object evalArrayLiteral(Expr.ArrayLiteral e) {
        List<Object> elements = new ArrayList<>();
        for (Expr elem : e.elements()) {
            elements.add(evaluate(elem));
        }
        return new LioArray(elements);
    }

    /** 对象字面量求值 */
    private Object evalObjectLiteral(Expr.ObjectLiteral e) {
        Map<String, Object> map = new HashMap<>();
        for (Expr.Property prop : e.properties()) {
            String key = prop.computed() ? stringify(evaluate(prop.value())) : prop.key().lexeme();
            Object value = prop.computed() ? evaluate(prop.value()) : evaluate(prop.value());
            // 字符串 key 去掉引号
            if (prop.key().type() == TokenType.STRING && prop.key().literal() != null) {
                key = (String) prop.key().literal();
            }
            map.put(key, value);
        }
        return map;
    }

    /** new 表达式求值 */
    private Object evalNew(Expr.NewExpr e) {
        Object callee = evaluate(e.callee());
        List<Object> args = new ArrayList<>();
        for (Expr arg : e.arguments()) {
            args.add(evaluate(arg));
        }
        if (callee instanceof LioCallable callable) {
            return callable.call(this, args);
        }
        throw new RuntimeException("'" + stringify(callee) + "' 不是构造函数");
    }

    /** 自增/自减求值 */
    private Object evalUpdate(Expr.UpdateExpr e) {
        if (e.operand() instanceof Expr.Identifier id) {
            double value = toNumber(environment.get(id.name().lexeme()));
            double newValue = e.operator().type() == TokenType.PLUS_PLUS ? value + 1 : value - 1;
            environment.set(id.name().lexeme(), newValue);
            return e.prefix() ? newValue : value;
        }
        throw new RuntimeException("自增/自减运算符需要变量操作数");
    }

    // ==================== 数组/字符串内建属性 ====================

    /** 数组属性和方法 */
    private Object arrayProperty(LioArray arr, String name) {
        return switch (name) {
            case "length" -> (double) arr.length();
            case "push" -> (LioCallable) new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> arguments) {
                    for (Object arg : arguments) arr.push(arg);
                    return (double) arr.length();
                }
                @Override
                public int arity() { return -1; }
            };
            case "pop" -> (LioCallable) new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> arguments) {
                    return arr.pop();
                }
                @Override
                public int arity() { return 0; }
            };
            default -> throw new RuntimeException("数组没有属性: " + name);
        };
    }

    /** 字符串属性和方法 */
    private Object stringProperty(String str, String name) {
        return switch (name) {
            case "length" -> (double) str.length();
            case "toUpperCase" -> (LioCallable) new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> arguments) {
                    return str.toUpperCase();
                }
                @Override
                public int arity() { return 0; }
            };
            case "toLowerCase" -> (LioCallable) new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> arguments) {
                    return str.toLowerCase();
                }
                @Override
                public int arity() { return 0; }
            };
            case "indexOf" -> (LioCallable) new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> arguments) {
                    return (double) str.indexOf(stringify(arguments.getFirst()));
                }
                @Override
                public int arity() { return 1; }
            };
            case "substring" -> (LioCallable) new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> arguments) {
                    int start = (int) toNumber(arguments.get(0));
                    int end = arguments.size() > 1 ? (int) toNumber(arguments.get(1)) : str.length();
                    return str.substring(start, end);
                }
                @Override
                public int arity() { return -1; }
            };
            default -> throw new RuntimeException("字符串没有属性: " + name);
        };
    }

    // ==================== 类型工具方法 ====================

    /** 判断值的真假 */
    private boolean isTruthy(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        if (value instanceof Double d) return d != 0 && !d.isNaN();
        if (value instanceof String s) return !s.isEmpty();
        return true;
    }

    /** 判断两值是否相等 */
    private boolean isEqual(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null) return false;
        return a.equals(b);
    }

    /** 将值转为数字 */
    private static double toNumber(Object value) {
        if (value == null) return 0;
        if (value instanceof Double d) return d;
        if (value instanceof Boolean b) return b ? 1 : 0;
        if (value instanceof String s) {
            try { return Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; }
        }
        return Double.NaN;
    }

    /** 获取 typeof 字符串 */
    private String typeofValue(Object value) {
        if (value == null) return "undefined";
        if (value instanceof Boolean) return "boolean";
        if (value instanceof Double) return "number";
        if (value instanceof String) return "string";
        if (value instanceof LioCallable) return "function";
        return "object";
    }

    /** 将值转为可打印字符串 */
    public static String stringify(Object value) {
        if (value == null) return "undefined";
        if (value instanceof Double d) {
            if (d == Math.floor(d) && !Double.isInfinite(d)) {
                return String.valueOf(d.longValue());
            }
            return d.toString();
        }
        return value.toString();
    }

    public Environment getGlobals() {
        return globals;
    }

    /** 设置当前执行文件的目录（用于模块路径解析） */
    public void setCurrentDir(Path currentDir) {
        this.currentDir = currentDir;
    }

    /** 获取模块加载器（懒初始化） */
    private ModuleLoader getModuleLoader() {
        if (moduleLoader == null) {
            moduleLoader = new ModuleLoader(this);
        }
        return moduleLoader;
    }
}
