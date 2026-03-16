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
    /** 当前执行文件的目录 */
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
        LioCallable printFn = nativePrintFn("print", stdout);

        // console 对象
        Map<String, Object> console = new HashMap<>();
        console.put("log", nativePrintFn("log", stdout));
        console.put("error", nativePrintFn("error", stderr));
        console.put("warn", nativePrintFn("warn", stderr));
        globals.define("console", console);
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
            @Override public int arity() { return 1; }
            @Override public String toString() { return "<native function parseInt>"; }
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
            @Override public int arity() { return 1; }
            @Override public String toString() { return "<native function parseFloat>"; }
        });

        // isNaN
        globals.define("isNaN", new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                if (arguments.isEmpty()) return true;
                double val = toNumber(arguments.getFirst());
                return Double.isNaN(val);
            }
            @Override public int arity() { return 1; }
        });

        // isFinite
        globals.define("isFinite", new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                if (arguments.isEmpty()) return false;
                double val = toNumber(arguments.getFirst());
                return Double.isFinite(val);
            }
            @Override public int arity() { return 1; }
        });

        // Math 对象
        Map<String, Object> math = new HashMap<>();
        math.put("floor", nativeMathFn(args -> Math.floor(toNumber(args.getFirst()))));
        math.put("ceil", nativeMathFn(args -> Math.ceil(toNumber(args.getFirst()))));
        math.put("round", nativeMathFn(args -> (double) Math.round(toNumber(args.getFirst()))));
        math.put("abs", nativeMathFn(args -> Math.abs(toNumber(args.getFirst()))));
        math.put("sqrt", nativeMathFn(args -> Math.sqrt(toNumber(args.getFirst()))));
        math.put("min", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                double min = Double.POSITIVE_INFINITY;
                for (Object arg : arguments) min = Math.min(min, toNumber(arg));
                return min;
            }
            @Override public int arity() { return -1; }
        });
        math.put("max", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                double max = Double.NEGATIVE_INFINITY;
                for (Object arg : arguments) max = Math.max(max, toNumber(arg));
                return max;
            }
            @Override public int arity() { return -1; }
        });
        math.put("pow", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return Math.pow(toNumber(arguments.get(0)), toNumber(arguments.get(1)));
            }
            @Override public int arity() { return 2; }
        });
        math.put("random", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return Math.random();
            }
            @Override public int arity() { return 0; }
        });
        math.put("log", nativeMathFn(args -> Math.log(toNumber(args.getFirst()))));
        math.put("sin", nativeMathFn(args -> Math.sin(toNumber(args.getFirst()))));
        math.put("cos", nativeMathFn(args -> Math.cos(toNumber(args.getFirst()))));
        math.put("tan", nativeMathFn(args -> Math.tan(toNumber(args.getFirst()))));
        math.put("PI", Math.PI);
        math.put("E", Math.E);
        globals.define("Math", math);

        // Error 构造函数
        globals.define("Error", new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                String msg = arguments.isEmpty() ? "" : stringify(arguments.getFirst());
                return new LioError(msg);
            }
            @Override public int arity() { return -1; }
            @Override public String toString() { return "<native function Error>"; }
        });

        // JSON 对象
        Map<String, Object> json = new HashMap<>();
        json.put("stringify", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                if (arguments.isEmpty()) return "undefined";
                return jsonStringify(arguments.getFirst());
            }
            @Override public int arity() { return -1; }
        });
        json.put("parse", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                if (arguments.isEmpty()) throw new RuntimeException("JSON.parse 需要参数");
                // 简化实现：仅解析数字和字符串
                String src = stringify(arguments.getFirst());
                try {
                    return Double.parseDouble(src);
                } catch (NumberFormatException e) {
                    return src;
                }
            }
            @Override public int arity() { return 1; }
        });
        globals.define("JSON", json);

        // Array.isArray
        Map<String, Object> arrayObj = new HashMap<>();
        arrayObj.put("isArray", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return !arguments.isEmpty() && arguments.getFirst() instanceof LioArray;
            }
            @Override public int arity() { return 1; }
        });
        globals.define("Array", arrayObj);

        // Date.now
        Map<String, Object> dateObj = new HashMap<>();
        dateObj.put("now", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return (double) System.currentTimeMillis();
            }
            @Override public int arity() { return 0; }
        });
        globals.define("Date", dateObj);

        // String.fromCharCode
        Map<String, Object> stringObj = new HashMap<>();
        stringObj.put("fromCharCode", (LioCallable) new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                StringBuilder sb = new StringBuilder();
                for (Object arg : arguments) sb.append((char) (int) toNumber(arg));
                return sb.toString();
            }
            @Override public int arity() { return -1; }
        });
        globals.define("String", stringObj);
    }

    /** 创建打印内置函数 */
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
            @Override public int arity() { return -1; }
            @Override public String toString() { return "<native function " + name + ">"; }
        };
    }

    /** 创建单参数数学函数 */
    private LioCallable nativeMathFn(java.util.function.Function<List<Object>, Double> fn) {
        return new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return fn.apply(arguments);
            }
            @Override public int arity() { return 1; }
        };
    }

    // ==================== 执行入口 ====================

    /** 执行语句列表 */
    public void interpret(List<Stmt> statements) {
        for (Stmt stmt : statements) {
            execute(stmt);
        }
    }

    /** REPL 模式执行 */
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
            case Stmt.DestructuringDecl s -> executeDestructuring(s);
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
            case Stmt.ThrowStmt s -> executeThrow(s);
            case Stmt.TryCatchStmt s -> executeTryCatch(s);
            case Stmt.ImportStmt s -> executeImport(s);
            case Stmt.ExportStmt s -> execute(s.declaration());
        }
    }

    /** 执行变量声明（区分 var/let/const） */
    private void executeVarDecl(Stmt.VarDeclaration s) {
        Object value = s.initializer() != null ? evaluate(s.initializer()) : null;
        TokenType kind = s.kind().type();
        switch (kind) {
            case CONST -> {
                if (s.initializer() == null) {
                    throw new RuntimeException("const 声明必须初始化");
                }
                environment.defineConst(s.name().lexeme(), value);
            }
            case VAR -> environment.defineVar(s.name().lexeme(), value);
            default -> environment.define(s.name().lexeme(), value); // let
        }
    }

    /** 执行解构赋值声明 */
    @SuppressWarnings("unchecked")
    private void executeDestructuring(Stmt.DestructuringDecl s) {
        Object value = evaluate(s.initializer());
        TokenType kind = s.kind().type();

        if (s.isArray()) {
            // 数组解构
            if (!(value instanceof LioArray arr)) {
                throw new RuntimeException("数组解构需要数组值");
            }
            for (int i = 0; i < s.targets().size(); i++) {
                Stmt.DestructureTarget target = s.targets().get(i);
                Object elem = i < arr.length() ? arr.get(i) : null;
                if (elem == null && target.defaultValue() != null) {
                    elem = evaluate(target.defaultValue());
                }
                defineByKind(kind, target.alias().lexeme(), elem);
            }
        } else {
            // 对象解构
            if (!(value instanceof Map<?, ?> map)) {
                throw new RuntimeException("对象解构需要对象值");
            }
            Map<String, Object> objMap = (Map<String, Object>) map;
            for (Stmt.DestructureTarget target : s.targets()) {
                Object val = objMap.get(target.key().lexeme());
                if (val == null && target.defaultValue() != null) {
                    val = evaluate(target.defaultValue());
                }
                defineByKind(kind, target.alias().lexeme(), val);
            }
        }
    }

    /** 根据声明类型（var/let/const）定义变量 */
    private void defineByKind(TokenType kind, String name, Object value) {
        switch (kind) {
            case CONST -> environment.defineConst(name, value);
            case VAR -> environment.defineVar(name, value);
            default -> environment.define(name, value);
        }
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

    /** 执行 for-in 循环 */
    @SuppressWarnings("unchecked")
    private void executeForIn(Stmt.ForInStmt s) {
        Object iterable = evaluate(s.iterable());
        if (iterable instanceof Map<?, ?> map) {
            for (Object key : map.keySet()) {
                Environment loopEnv = new Environment(environment);
                loopEnv.define(s.name().lexeme(), stringify(key));
                try {
                    executeBlock(List.of(s.body()), loopEnv);
                } catch (BreakException e) { return; }
                catch (ContinueException e) { /* 继续 */ }
            }
        }
    }

    /** 执行 for-of 循环 */
    private void executeForOf(Stmt.ForOfStmt s) {
        Object iterable = evaluate(s.iterable());
        if (iterable instanceof LioArray arr) {
            for (Object elem : arr.getElements()) {
                Environment loopEnv = new Environment(environment);
                loopEnv.define(s.name().lexeme(), elem);
                try {
                    executeBlock(List.of(s.body()), loopEnv);
                } catch (BreakException e) { return; }
                catch (ContinueException e) { /* 继续 */ }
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
                if (isEqual(subject, caseValue)) matched = true;
            }
            if (!matched && clause.value() == null) matched = true;
            if (matched) {
                try {
                    for (Stmt bodyStmt : clause.body()) execute(bodyStmt);
                } catch (BreakException e) { return; }
            }
        }
    }

    /** 执行 throw 语句 */
    private void executeThrow(Stmt.ThrowStmt s) {
        Object value = evaluate(s.value());
        throw new LioRuntimeException(value);
    }

    /** 执行 try-catch-finally */
    private void executeTryCatch(Stmt.TryCatchStmt s) {
        try {
            executeBlock(s.tryBlock(), new Environment(environment));
        } catch (LioRuntimeException e) {
            // 自定义 throw 抛出的异常
            if (s.catchBlock() != null) {
                Environment catchEnv = new Environment(environment);
                if (s.param() != null) {
                    catchEnv.define(s.param().lexeme(), e.getValue());
                }
                executeBlock(s.catchBlock(), catchEnv);
            } else if (s.finallyBlock() == null) {
                throw e;
            }
        } catch (RuntimeException e) {
            // Java 原生 RuntimeException（包括解释器内部错误）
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

    /** 执行 import 语句 */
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
            case Expr.SuperExpr e -> evalSuper(e);
            case Expr.UpdateExpr e -> evalUpdate(e);
            case Expr.TypeofExpr e -> typeofValue(evaluate(e.operand()));
            case Expr.DeleteExpr e -> null;
            case Expr.VoidExpr e -> { evaluate(e.operand()); yield null; }
            case Expr.SpreadExpr e -> evaluate(e.operand());
            case Expr.TemplateLiteral e -> evalTemplateLiteral(e);
        };
    }

    /** super 表达式求值 */
    private Object evalSuper(Expr.SuperExpr e) {
        Object superVal = environment.get("super");
        if (!(superVal instanceof LioClass superclass)) {
            throw new RuntimeException("super 只能在类的方法中使用");
        }
        LioInstance instance = (LioInstance) environment.get("this");

        if (e.method() == null) {
            // super() — 调用父类构造器
            LioFunction constructor = superclass.findMethod("constructor");
            if (constructor != null) {
                return constructor.bind(instance, superclass.getSuperclass());
            }
            // 无构造器的父类，返回一个空操作的可调用对象
            return new LioCallable() {
                @Override
                public Object call(Interpreter interpreter, List<Object> args) { return null; }
                @Override public int arity() { return 0; }
            };
        }
        // super.method() — 调用父类方法
        LioFunction method = superclass.findMethod(e.method().lexeme());
        if (method == null) {
            throw new RuntimeException("父类没有方法: " + e.method().lexeme());
        }
        return method.bind(instance, superclass.getSuperclass());
    }

    /** 模板字符串插值求值 */
    private Object evalTemplateLiteral(Expr.TemplateLiteral e) {
        StringBuilder sb = new StringBuilder();
        List<String> strings = e.strings();
        List<Expr> expressions = e.expressions();
        for (int i = 0; i < strings.size(); i++) {
            sb.append(strings.get(i));
            if (i < expressions.size()) {
                sb.append(stringify(evaluate(expressions.get(i))));
            }
        }
        return sb.toString();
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
            case PLUS -> {
                if (left instanceof String || right instanceof String) yield stringify(left) + stringify(right);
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
            case LESS -> toNumber(left) < toNumber(right);
            case LESS_EQUAL -> toNumber(left) <= toNumber(right);
            case GREATER -> toNumber(left) > toNumber(right);
            case GREATER_EQUAL -> toNumber(left) >= toNumber(right);
            case EQUAL_EQUAL -> isEqual(left, right);
            case BANG_EQUAL -> !isEqual(left, right);
            case AMPERSAND -> (double) ((int) toNumber(left) & (int) toNumber(right));
            case PIPE -> (double) ((int) toNumber(left) | (int) toNumber(right));
            case CARET -> (double) ((int) toNumber(left) ^ (int) toNumber(right));
            case LESS_LESS -> (double) ((int) toNumber(left) << (int) toNumber(right));
            case GREATER_GREATER -> (double) ((int) toNumber(left) >> (int) toNumber(right));
            case GREATER_GREATER_GREATER -> (double) ((int) toNumber(left) >>> (int) toNumber(right));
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
            // 展开运算符支持
            if (arg instanceof Expr.SpreadExpr spread) {
                Object spreadVal = evaluate(spread.operand());
                if (spreadVal instanceof LioArray arr) {
                    args.addAll(arr.getElements());
                } else {
                    args.add(spreadVal);
                }
            } else {
                args.add(evaluate(arg));
            }
        }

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
        if (object instanceof LioError error) {
            return error.get(e.name().lexeme());
        }
        if (object instanceof Map<?, ?> map) {
            return ((Map<String, Object>) map).get(e.name().lexeme());
        }
        if (object instanceof LioArray arr) {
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
        if (object instanceof LioError error) {
            error.set(e.name().lexeme(), value);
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
            // 展开运算符支持
            if (elem instanceof Expr.SpreadExpr spread) {
                Object spreadVal = evaluate(spread.operand());
                if (spreadVal instanceof LioArray arr) {
                    elements.addAll(arr.getElements());
                } else {
                    elements.add(spreadVal);
                }
            } else {
                elements.add(evaluate(elem));
            }
        }
        return new LioArray(elements);
    }

    /** 对象字面量求值 */
    private Object evalObjectLiteral(Expr.ObjectLiteral e) {
        Map<String, Object> map = new HashMap<>();
        for (Expr.Property prop : e.properties()) {
            String key = prop.computed() ? stringify(evaluate(prop.value())) : prop.key().lexeme();
            Object value = prop.computed() ? evaluate(prop.value()) : evaluate(prop.value());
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

    // ==================== 数组内建属性和方法 ====================

    /** 数组属性和方法 */
    private Object arrayProperty(LioArray arr, String name) {
        return switch (name) {
            case "length" -> (double) arr.length();
            case "push" -> nativeArrayMethod(arr, args -> {
                for (Object arg : args) arr.push(arg);
                return (double) arr.length();
            }, -1);
            case "pop" -> nativeArrayMethod(arr, args -> arr.pop(), 0);
            case "shift" -> nativeArrayMethod(arr, args -> arr.shift(), 0);
            case "unshift" -> nativeArrayMethod(arr, args -> {
                arr.unshift(args);
                return (double) arr.length();
            }, -1);
            case "indexOf" -> nativeArrayMethod(arr, args -> {
                for (int i = 0; i < arr.length(); i++) {
                    if (isEqual(arr.get(i), args.getFirst())) return (double) i;
                }
                return -1.0;
            }, 1);
            case "includes" -> nativeArrayMethod(arr, args -> {
                for (int i = 0; i < arr.length(); i++) {
                    if (isEqual(arr.get(i), args.getFirst())) return true;
                }
                return false;
            }, 1);
            case "join" -> nativeArrayMethod(arr, args -> {
                String sep = args.isEmpty() ? "," : stringify(args.getFirst());
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    if (i > 0) sb.append(sep);
                    sb.append(stringify(arr.get(i)));
                }
                return sb.toString();
            }, -1);
            case "reverse" -> nativeArrayMethod(arr, args -> {
                arr.reverse();
                return arr;
            }, 0);
            case "slice" -> nativeArrayMethod(arr, args -> {
                int start = args.isEmpty() ? 0 : (int) toNumber(args.getFirst());
                int end = args.size() > 1 ? (int) toNumber(args.get(1)) : arr.length();
                if (start < 0) start = Math.max(0, arr.length() + start);
                if (end < 0) end = Math.max(0, arr.length() + end);
                List<Object> result = new ArrayList<>();
                for (int i = start; i < Math.min(end, arr.length()); i++) {
                    result.add(arr.get(i));
                }
                return new LioArray(result);
            }, -1);
            case "concat" -> nativeArrayMethod(arr, args -> {
                List<Object> result = new ArrayList<>(arr.getElements());
                for (Object arg : args) {
                    if (arg instanceof LioArray other) {
                        result.addAll(other.getElements());
                    } else {
                        result.add(arg);
                    }
                }
                return new LioArray(result);
            }, -1);
            case "map" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                List<Object> result = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    result.add(fn.call(this, List.of(arr.get(i), (double) i, arr)));
                }
                return new LioArray(result);
            }, 1);
            case "filter" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                List<Object> result = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    Object elem = arr.get(i);
                    if (isTruthy(fn.call(this, List.of(elem, (double) i, arr)))) {
                        result.add(elem);
                    }
                }
                return new LioArray(result);
            }, 1);
            case "reduce" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                Object acc = args.size() > 1 ? args.get(1) : arr.get(0);
                int startIdx = args.size() > 1 ? 0 : 1;
                for (int i = startIdx; i < arr.length(); i++) {
                    acc = fn.call(this, List.of(acc, arr.get(i), (double) i, arr));
                }
                return acc;
            }, -1);
            case "forEach" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                for (int i = 0; i < arr.length(); i++) {
                    fn.call(this, List.of(arr.get(i), (double) i, arr));
                }
                return null;
            }, 1);
            case "find" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                for (int i = 0; i < arr.length(); i++) {
                    Object elem = arr.get(i);
                    if (isTruthy(fn.call(this, List.of(elem, (double) i, arr)))) return elem;
                }
                return null;
            }, 1);
            case "findIndex" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                for (int i = 0; i < arr.length(); i++) {
                    if (isTruthy(fn.call(this, List.of(arr.get(i), (double) i, arr)))) return (double) i;
                }
                return -1.0;
            }, 1);
            case "every" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                for (int i = 0; i < arr.length(); i++) {
                    if (!isTruthy(fn.call(this, List.of(arr.get(i), (double) i, arr)))) return false;
                }
                return true;
            }, 1);
            case "some" -> nativeArrayMethod(arr, args -> {
                LioCallable fn = (LioCallable) args.getFirst();
                for (int i = 0; i < arr.length(); i++) {
                    if (isTruthy(fn.call(this, List.of(arr.get(i), (double) i, arr)))) return true;
                }
                return false;
            }, 1);
            case "flat" -> nativeArrayMethod(arr, args -> {
                List<Object> result = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    Object elem = arr.get(i);
                    if (elem instanceof LioArray innerArr) {
                        result.addAll(innerArr.getElements());
                    } else {
                        result.add(elem);
                    }
                }
                return new LioArray(result);
            }, 0);
            case "sort" -> nativeArrayMethod(arr, args -> {
                if (args.isEmpty()) {
                    arr.getElements().sort((a, b) -> stringify(a).compareTo(stringify(b)));
                } else {
                    LioCallable fn = (LioCallable) args.getFirst();
                    arr.getElements().sort((a, b) -> {
                        double r = toNumber(fn.call(this, List.of(a, b)));
                        return (int) r;
                    });
                }
                return arr;
            }, -1);
            case "fill" -> nativeArrayMethod(arr, args -> {
                Object fillVal = args.isEmpty() ? null : args.getFirst();
                int start = args.size() > 1 ? (int) toNumber(args.get(1)) : 0;
                int end = args.size() > 2 ? (int) toNumber(args.get(2)) : arr.length();
                for (int i = start; i < end; i++) arr.set(i, fillVal);
                return arr;
            }, -1);
            case "splice" -> nativeArrayMethod(arr, args -> {
                int start = args.isEmpty() ? 0 : (int) toNumber(args.getFirst());
                int deleteCount = args.size() > 1 ? (int) toNumber(args.get(1)) : arr.length() - start;
                List<Object> removed = arr.splice(start, deleteCount);
                // 插入元素
                for (int i = 2; i < args.size(); i++) {
                    arr.getElements().add(start + (i - 2), args.get(i));
                }
                return new LioArray(removed);
            }, -1);
            default -> throw new RuntimeException("数组没有属性: " + name);
        };
    }

    /** 创建数组方法的工具函数 */
    private LioCallable nativeArrayMethod(LioArray arr, java.util.function.Function<List<Object>, Object> fn, int arity) {
        return new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return fn.apply(arguments);
            }
            @Override public int arity() { return arity; }
        };
    }

    // ==================== 字符串内建属性和方法 ====================

    /** 字符串属性和方法 */
    private Object stringProperty(String str, String name) {
        return switch (name) {
            case "length" -> (double) str.length();
            case "toUpperCase" -> nativeStringMethod(str, args -> str.toUpperCase(), 0);
            case "toLowerCase" -> nativeStringMethod(str, args -> str.toLowerCase(), 0);
            case "trim" -> nativeStringMethod(str, args -> str.trim(), 0);
            case "trimStart" -> nativeStringMethod(str, args -> str.stripLeading(), 0);
            case "trimEnd" -> nativeStringMethod(str, args -> str.stripTrailing(), 0);
            case "indexOf" -> nativeStringMethod(str, args -> (double) str.indexOf(stringify(args.getFirst())), 1);
            case "lastIndexOf" -> nativeStringMethod(str, args -> (double) str.lastIndexOf(stringify(args.getFirst())), 1);
            case "includes" -> nativeStringMethod(str, args -> str.contains(stringify(args.getFirst())), 1);
            case "startsWith" -> nativeStringMethod(str, args -> str.startsWith(stringify(args.getFirst())), 1);
            case "endsWith" -> nativeStringMethod(str, args -> str.endsWith(stringify(args.getFirst())), 1);
            case "charAt" -> nativeStringMethod(str, args -> {
                int idx = (int) toNumber(args.getFirst());
                if (idx < 0 || idx >= str.length()) return "";
                return String.valueOf(str.charAt(idx));
            }, 1);
            case "charCodeAt" -> nativeStringMethod(str, args -> {
                int idx = (int) toNumber(args.getFirst());
                if (idx < 0 || idx >= str.length()) return Double.NaN;
                return (double) str.charAt(idx);
            }, 1);
            case "substring" -> nativeStringMethod(str, args -> {
                int start = (int) toNumber(args.get(0));
                int end = args.size() > 1 ? (int) toNumber(args.get(1)) : str.length();
                return str.substring(Math.max(0, start), Math.min(end, str.length()));
            }, -1);
            case "slice" -> nativeStringMethod(str, args -> {
                int start = (int) toNumber(args.get(0));
                int end = args.size() > 1 ? (int) toNumber(args.get(1)) : str.length();
                if (start < 0) start = Math.max(0, str.length() + start);
                if (end < 0) end = Math.max(0, str.length() + end);
                if (start >= end) return "";
                return str.substring(start, Math.min(end, str.length()));
            }, -1);
            case "split" -> nativeStringMethod(str, args -> {
                String sep = args.isEmpty() ? "" : stringify(args.getFirst());
                String[] parts;
                if (sep.isEmpty()) {
                    // 按字符分割
                    parts = new String[str.length()];
                    for (int i = 0; i < str.length(); i++) parts[i] = String.valueOf(str.charAt(i));
                } else {
                    parts = str.split(java.util.regex.Pattern.quote(sep), -1);
                }
                List<Object> list = new ArrayList<>();
                for (String p : parts) list.add(p);
                return new LioArray(list);
            }, -1);
            case "replace" -> nativeStringMethod(str, args -> {
                String target = stringify(args.get(0));
                String replacement = stringify(args.get(1));
                return str.replaceFirst(java.util.regex.Pattern.quote(target), java.util.regex.Matcher.quoteReplacement(replacement));
            }, 2);
            case "replaceAll" -> nativeStringMethod(str, args -> {
                String target = stringify(args.get(0));
                String replacement = stringify(args.get(1));
                return str.replace(target, replacement);
            }, 2);
            case "repeat" -> nativeStringMethod(str, args -> {
                int count = (int) toNumber(args.getFirst());
                return str.repeat(Math.max(0, count));
            }, 1);
            case "padStart" -> nativeStringMethod(str, args -> {
                int targetLen = (int) toNumber(args.getFirst());
                String pad = args.size() > 1 ? stringify(args.get(1)) : " ";
                StringBuilder sb = new StringBuilder(str);
                while (sb.length() < targetLen) sb.insert(0, pad);
                return sb.substring(sb.length() - targetLen);
            }, -1);
            case "padEnd" -> nativeStringMethod(str, args -> {
                int targetLen = (int) toNumber(args.getFirst());
                String pad = args.size() > 1 ? stringify(args.get(1)) : " ";
                StringBuilder sb = new StringBuilder(str);
                while (sb.length() < targetLen) sb.append(pad);
                return sb.substring(0, targetLen);
            }, -1);
            case "match" -> nativeStringMethod(str, args -> {
                // 简化实现：检查是否包含
                return str.contains(stringify(args.getFirst()));
            }, 1);
            default -> throw new RuntimeException("字符串没有属性: " + name);
        };
    }

    /** 创建字符串方法的工具函数 */
    private LioCallable nativeStringMethod(String str, java.util.function.Function<List<Object>, Object> fn, int arity) {
        return new LioCallable() {
            @Override
            public Object call(Interpreter interpreter, List<Object> arguments) {
                return fn.apply(arguments);
            }
            @Override public int arity() { return arity; }
        };
    }

    // ==================== JSON 序列化 ====================

    /** 将 Lio 值序列化为 JSON 字符串 */
    @SuppressWarnings("unchecked")
    private String jsonStringify(Object value) {
        if (value == null) return "null";
        if (value instanceof Boolean) return value.toString();
        if (value instanceof Double d) {
            if (d == Math.floor(d) && !Double.isInfinite(d)) return String.valueOf(d.longValue());
            return d.toString();
        }
        if (value instanceof String s) return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        if (value instanceof LioArray arr) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.length(); i++) {
                if (i > 0) sb.append(",");
                sb.append(jsonStringify(arr.get(i)));
            }
            sb.append("]");
            return sb.toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : ((Map<String, Object>) map).entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append("\"").append(entry.getKey()).append("\":");
                sb.append(jsonStringify(entry.getValue()));
            }
            sb.append("}");
            return sb.toString();
        }
        if (value instanceof LioCallable) return "undefined";
        return "\"" + value.toString() + "\"";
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
        if (value instanceof LioArray arr) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.length(); i++) {
                if (i > 0) sb.append(", ");
                Object elem = arr.get(i);
                if (elem instanceof String) sb.append("'").append(elem).append("'");
                else sb.append(stringify(elem));
            }
            sb.append("]");
            return sb.toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{ ");
            boolean first = true;
            for (var entry : map.entrySet()) {
                if (!first) sb.append(", ");
                first = false;
                sb.append(entry.getKey()).append(": ").append(stringify(entry.getValue()));
            }
            sb.append(" }");
            return sb.toString();
        }
        return value.toString();
    }

    public Environment getGlobals() {
        return globals;
    }

    /** 设置当前执行文件的目录 */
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
