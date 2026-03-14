package com.lio.runtime;

import com.lio.ast.Stmt;
import com.lio.lexer.Lexer;
import com.lio.parser.Parser;
import com.lio.token.Token;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 树遍历解释器的单元测试，通过捕获输出验证执行结果
 */
class InterpreterTest {

    private ByteArrayOutputStream stdoutBuffer;
    private ByteArrayOutputStream stderrBuffer;
    private Interpreter interpreter;

    @BeforeEach
    void setUp() {
        stdoutBuffer = new ByteArrayOutputStream();
        stderrBuffer = new ByteArrayOutputStream();
        // 使用自定义输出流捕获 print 输出
        LioOutputStream stdout = new LioOutputStream(FileDescriptor.out) {
            @Override
            public void write(String text) {
                stdoutBuffer.writeBytes(text.getBytes(StandardCharsets.UTF_8));
            }
            @Override
            public void writeln(String text) {
                stdoutBuffer.writeBytes((text + "\n").getBytes(StandardCharsets.UTF_8));
            }
            @Override
            public void writeBytes(byte[] data) {
                stdoutBuffer.writeBytes(data);
            }
        };
        LioOutputStream stderr = new LioOutputStream(FileDescriptor.err) {
            @Override
            public void write(String text) {
                stderrBuffer.writeBytes(text.getBytes(StandardCharsets.UTF_8));
            }
            @Override
            public void writeln(String text) {
                stderrBuffer.writeBytes((text + "\n").getBytes(StandardCharsets.UTF_8));
            }
            @Override
            public void writeBytes(byte[] data) {
                stderrBuffer.writeBytes(data);
            }
        };
        interpreter = new Interpreter(stdout, stderr);
    }

    /** 执行源码 */
    private void run(String source) {
        List<Token> tokens = new Lexer(source).scanTokens();
        List<Stmt> stmts = new Parser(tokens).parse();
        interpreter.interpret(stmts);
    }

    /** 执行源码并返回标准输出内容（每次调用重置 buffer 和解释器） */
    private String runAndCapture(String source) {
        // 每次重置以保证测试隔离
        stdoutBuffer.reset();
        stderrBuffer.reset();
        setUp();
        run(source);
        return stdoutBuffer.toString(StandardCharsets.UTF_8).trim();
    }

    // ==================== 算术运算 ====================

    @Test
    void shouldEvaluateAddition() {
        assertEquals("3", runAndCapture("print(1 + 2);"));
    }

    @Test
    void shouldEvaluateSubtraction() {
        assertEquals("5", runAndCapture("print(10 - 5);"));
    }

    @Test
    void shouldEvaluateMultiplication() {
        assertEquals("12", runAndCapture("print(3 * 4);"));
    }

    @Test
    void shouldEvaluateDivision() {
        assertEquals("5", runAndCapture("print(10 / 2);"));
    }

    @Test
    void shouldEvaluateModulo() {
        assertEquals("1", runAndCapture("print(7 % 3);"));
    }

    @Test
    void shouldHandleDivisionByZero() {
        assertEquals("NaN", runAndCapture("print(0 / 0);"));
    }

    @Test
    void shouldConcatenateStrings() {
        assertEquals("hello world", runAndCapture("print(\"hello\" + \" \" + \"world\");"));
    }

    @Test
    void shouldConcatenateStringAndNumber() {
        assertEquals("value: 42", runAndCapture("print(\"value: \" + 42);"));
    }

    // ==================== 比较运算 ====================

    @Test
    void shouldCompareNumbers() {
        assertEquals("true", runAndCapture("print(1 < 2);"));
        assertEquals("false", runAndCapture("print(2 < 1);"));
        assertEquals("true", runAndCapture("print(2 <= 2);"));
        assertEquals("true", runAndCapture("print(3 > 2);"));
        assertEquals("true", runAndCapture("print(2 >= 2);"));
    }

    @Test
    void shouldCheckEquality() {
        assertEquals("true", runAndCapture("print(1 == 1);"));
        assertEquals("false", runAndCapture("print(1 == 2);"));
        assertEquals("true", runAndCapture("print(1 != 2);"));
        assertEquals("true", runAndCapture("print(\"a\" == \"a\");"));
    }

    // ==================== 逻辑运算 ====================

    @Test
    void shouldEvaluateLogicalAnd() {
        assertEquals("false", runAndCapture("print(true && false);"));
        assertEquals("true", runAndCapture("print(true && true);"));
    }

    @Test
    void shouldEvaluateLogicalOr() {
        assertEquals("true", runAndCapture("print(true || false);"));
        assertEquals("false", runAndCapture("print(false || false);"));
    }

    @Test
    void shouldShortCircuitAnd() {
        // false && (副作用不应执行)
        assertEquals("false", runAndCapture("print(false && 42);"));
    }

    @Test
    void shouldShortCircuitOr() {
        // true || (副作用不应执行)
        assertEquals("true", runAndCapture("print(true || 42);"));
    }

    @Test
    void shouldEvaluateNot() {
        assertEquals("false", runAndCapture("print(!true);"));
        assertEquals("true", runAndCapture("print(!false);"));
        assertEquals("true", runAndCapture("print(!null);"));
    }

    // ==================== 一元运算 ====================

    @Test
    void shouldNegateNumber() {
        assertEquals("-5", runAndCapture("print(-5);"));
    }

    @Test
    void shouldBitwiseNot() {
        assertEquals("-1", runAndCapture("print(~0);"));
    }

    // ==================== 变量 ====================

    @Test
    void shouldDeclareAndUseVariable() {
        assertEquals("42", runAndCapture("var x = 42; print(x);"));
    }

    @Test
    void shouldDeclareWithoutInitializer() {
        assertEquals("undefined", runAndCapture("var x; print(x);"));
    }

    @Test
    void shouldAssignVariable() {
        assertEquals("10", runAndCapture("var x = 5; x = 10; print(x);"));
    }

    @Test
    void shouldThrowOnUndefinedVariable() {
        assertThrows(RuntimeException.class, () -> run("print(undeclared);"));
    }

    // ==================== 作用域 ====================

    @Test
    void shouldSupportBlockScope() {
        assertEquals("10", runAndCapture("""
            var x = 10;
            {
                var y = 20;
            }
            print(x);
        """));
    }

    @Test
    void shouldSupportClosure() {
        assertEquals("10", runAndCapture("""
            function makeCounter() {
                var count = 0;
                return function() {
                    count = count + 10;
                    return count;
                };
            }
            var counter = makeCounter();
            print(counter());
        """));
    }

    // ==================== 控制流 ====================

    @Test
    void shouldExecuteIfThen() {
        assertEquals("yes", runAndCapture("if (true) { print(\"yes\"); }"));
    }

    @Test
    void shouldExecuteIfElse() {
        assertEquals("no", runAndCapture("if (false) { print(\"yes\"); } else { print(\"no\"); }"));
    }

    @Test
    void shouldExecuteWhileLoop() {
        assertEquals("0\n1\n2", runAndCapture("""
            var i = 0;
            while (i < 3) {
                print(i);
                i = i + 1;
            }
        """));
    }

    @Test
    void shouldExecuteDoWhileLoop() {
        assertEquals("0", runAndCapture("""
            var i = 0;
            do {
                print(i);
                i = i + 1;
            } while (i < 1);
        """));
    }

    @Test
    void shouldExecuteForLoop() {
        assertEquals("0\n1\n2", runAndCapture("""
            for (var i = 0; i < 3; i++) {
                print(i);
            }
        """));
    }

    @Test
    void shouldHandleBreak() {
        assertEquals("0\n1", runAndCapture("""
            for (var i = 0; i < 5; i++) {
                if (i == 2) { break; }
                print(i);
            }
        """));
    }

    @Test
    void shouldHandleContinue() {
        assertEquals("0\n2\n4", runAndCapture("""
            for (var i = 0; i < 5; i++) {
                if (i % 2 != 0) { continue; }
                print(i);
            }
        """));
    }

    @Test
    void shouldExecuteSwitch() {
        assertEquals("one", runAndCapture("""
            var x = 1;
            switch (x) {
                case 1:
                    print("one");
                    break;
                case 2:
                    print("two");
                    break;
                default:
                    print("other");
            }
        """));
    }

    @Test
    void shouldExecuteSwitchDefault() {
        assertEquals("other", runAndCapture("""
            var x = 99;
            switch (x) {
                case 1:
                    print("one");
                    break;
                default:
                    print("other");
            }
        """));
    }

    // ==================== 函数 ====================

    @Test
    void shouldDeclareFunctionAndCall() {
        assertEquals("3", runAndCapture("""
            function add(a, b) { return a + b; }
            print(add(1, 2));
        """));
    }

    @Test
    void shouldSupportRecursion() {
        assertEquals("120", runAndCapture("""
            function factorial(n) {
                if (n <= 1) { return 1; }
                return n * factorial(n - 1);
            }
            print(factorial(5));
        """));
    }

    @Test
    void shouldSupportArrowFunction() {
        assertEquals("6", runAndCapture("""
            var double = (x) => x * 2;
            print(double(3));
        """));
    }

    @Test
    void shouldSupportFunctionExpression() {
        assertEquals("hello", runAndCapture("""
            var greet = function(name) { return "hello"; };
            print(greet("world"));
        """));
    }

    @Test
    void shouldSupportHigherOrderFunction() {
        assertEquals("10", runAndCapture("""
            function apply(fn, x) { return fn(x); }
            function double(n) { return n * 2; }
            print(apply(double, 5));
        """));
    }

    // ==================== 类 ====================

    @Test
    void shouldCreateClassAndInstance() {
        assertEquals("hello", runAndCapture("""
            class Greeter {
                constructor(msg) {
                    this.msg = msg;
                }
                greet() {
                    return this.msg;
                }
            }
            var g = new Greeter("hello");
            print(g.greet());
        """));
    }

    @Test
    void shouldSupportInheritance() {
        // 继承测试：子类继承父类方法
        assertEquals("hello from parent", runAndCapture("""
            class Parent {
                greet() {
                    return "hello from parent";
                }
            }
            class Child extends Parent {}
            var c = new Child();
            print(c.greet());
        """));
    }

    @Test
    void shouldSupportInstanceof() {
        assertEquals("true", runAndCapture("""
            class Foo {}
            var f = new Foo();
            print(f instanceof Foo);
        """));
    }

    // ==================== 数组 ====================

    @Test
    void shouldCreateAndAccessArray() {
        assertEquals("2", runAndCapture("""
            var arr = [1, 2, 3];
            print(arr[1]);
        """));
    }

    @Test
    void shouldGetArrayLength() {
        assertEquals("3", runAndCapture("""
            var arr = [1, 2, 3];
            print(arr.length);
        """));
    }

    @Test
    void shouldPushToArray() {
        assertEquals("4", runAndCapture("""
            var arr = [1, 2, 3];
            arr.push(4);
            print(arr[3]);
        """));
    }

    @Test
    void shouldPopFromArray() {
        assertEquals("3", runAndCapture("""
            var arr = [1, 2, 3];
            var last = arr.pop();
            print(last);
        """));
    }

    @Test
    void shouldSetArrayByIndex() {
        assertEquals("99", runAndCapture("""
            var arr = [1, 2, 3];
            arr[1] = 99;
            print(arr[1]);
        """));
    }

    @Test
    void shouldForOfArray() {
        assertEquals("1\n2\n3", runAndCapture("""
            var arr = [1, 2, 3];
            for (let item of arr) {
                print(item);
            }
        """));
    }

    // ==================== 对象 ====================

    @Test
    void shouldCreateAndAccessObject() {
        assertEquals("42", runAndCapture("""
            var obj = {x: 42, y: 10};
            print(obj.x);
        """));
    }

    @Test
    void shouldSetObjectProperty() {
        assertEquals("99", runAndCapture("""
            var obj = {x: 1};
            obj.x = 99;
            print(obj.x);
        """));
    }

    @Test
    void shouldAccessObjectByIndex() {
        assertEquals("42", runAndCapture("""
            var obj = {x: 42};
            print(obj["x"]);
        """));
    }

    @Test
    void shouldForInObject() {
        // for-in 遍历对象属性名
        String output = runAndCapture("""
            var obj = {a: 1, b: 2};
            for (var key in obj) {
                print(key);
            }
        """);
        // HashMap 顺序不确定，只检查包含
        assertTrue(output.contains("a"));
        assertTrue(output.contains("b"));
    }

    // ==================== 字符串方法 ====================

    @Test
    void shouldGetStringLength() {
        assertEquals("5", runAndCapture("print(\"hello\".length);"));
    }

    @Test
    void shouldConvertToUpperCase() {
        assertEquals("HELLO", runAndCapture("print(\"hello\".toUpperCase());"));
    }

    @Test
    void shouldConvertToLowerCase() {
        assertEquals("hello", runAndCapture("print(\"HELLO\".toLowerCase());"));
    }

    @Test
    void shouldFindIndexOf() {
        assertEquals("2", runAndCapture("print(\"hello\".indexOf(\"llo\"));"));
    }

    @Test
    void shouldGetSubstring() {
        assertEquals("llo", runAndCapture("print(\"hello\".substring(2));"));
    }

    @Test
    void shouldAccessStringByIndex() {
        assertEquals("e", runAndCapture("print(\"hello\"[1]);"));
    }

    // ==================== 内置函数 ====================

    @Test
    void shouldParseIntSuccessfully() {
        assertEquals("42", runAndCapture("print(parseInt(\"42\"));"));
    }

    @Test
    void shouldParseIntReturnNaN() {
        assertEquals("NaN", runAndCapture("print(parseInt(\"abc\"));"));
    }

    @Test
    void shouldParseFloat() {
        assertEquals("3.14", runAndCapture("print(parseFloat(\"3.14\"));"));
    }

    @Test
    void shouldSupportConsoleLog() {
        assertEquals("hello", runAndCapture("console.log(\"hello\");"));
    }

    @Test
    void shouldSupportConsoleError() {
        run("console.error(\"err\");");
        assertEquals("err\n", stderrBuffer.toString(StandardCharsets.UTF_8));
    }

    @Test
    void shouldSupportMathFloor() {
        assertEquals("3", runAndCapture("print(Math.floor(3.7));"));
    }

    @Test
    void shouldSupportMathCeil() {
        assertEquals("4", runAndCapture("print(Math.ceil(3.1));"));
    }

    @Test
    void shouldSupportMathAbs() {
        assertEquals("5", runAndCapture("print(Math.abs(-5));"));
    }

    @Test
    void shouldSupportMathSqrt() {
        assertEquals("3", runAndCapture("print(Math.sqrt(9));"));
    }

    @Test
    void shouldSupportMathPow() {
        assertEquals("8", runAndCapture("print(Math.pow(2, 3));"));
    }

    @Test
    void shouldSupportMathPI() {
        String result = runAndCapture("print(Math.PI);");
        assertTrue(result.startsWith("3.14159"));
    }

    // ==================== 异常处理 ====================

    @Test
    void shouldCatchException() {
        assertEquals("caught: oops", runAndCapture("""
            try {
                throw "oops";
            } catch (e) {
                print("caught: " + e);
            }
        """));
    }

    @Test
    void shouldExecuteFinally() {
        assertEquals("try\nfinally", runAndCapture("""
            try {
                print("try");
            } finally {
                print("finally");
            }
        """));
    }

    @Test
    void shouldExecuteFinallyAfterCatch() {
        assertEquals("caught\nfinally", runAndCapture("""
            try {
                throw "err";
            } catch (e) {
                print("caught");
            } finally {
                print("finally");
            }
        """));
    }

    // ==================== 复合赋值 ====================

    @Test
    void shouldSupportCompoundAssignment() {
        assertEquals("15", runAndCapture("var x = 10; x += 5; print(x);"));
        assertEquals("5", runAndCapture("var x = 10; x -= 5; print(x);"));
        assertEquals("20", runAndCapture("var x = 10; x *= 2; print(x);"));
        assertEquals("5", runAndCapture("var x = 10; x /= 2; print(x);"));
        assertEquals("1", runAndCapture("var x = 10; x %= 3; print(x);"));
    }

    @Test
    void shouldCompoundAssignStrings() {
        assertEquals("hello world", runAndCapture("var s = \"hello\"; s += \" world\"; print(s);"));
    }

    // ==================== 自增自减 ====================

    @Test
    void shouldPrefixIncrement() {
        assertEquals("6", runAndCapture("var x = 5; print(++x);"));
    }

    @Test
    void shouldPostfixIncrement() {
        assertEquals("5", runAndCapture("var x = 5; print(x++);"));
    }

    @Test
    void shouldPrefixDecrement() {
        assertEquals("4", runAndCapture("var x = 5; print(--x);"));
    }

    @Test
    void shouldPostfixDecrement() {
        assertEquals("5", runAndCapture("var x = 5; print(x--);"));
    }

    // ==================== typeof ====================

    @Test
    void shouldReturnTypeofNumber() {
        assertEquals("number", runAndCapture("print(typeof 42);"));
    }

    @Test
    void shouldReturnTypeofString() {
        assertEquals("string", runAndCapture("print(typeof \"hello\");"));
    }

    @Test
    void shouldReturnTypeofBoolean() {
        assertEquals("boolean", runAndCapture("print(typeof true);"));
    }

    @Test
    void shouldReturnTypeofNull() {
        assertEquals("undefined", runAndCapture("print(typeof null);"));
    }

    @Test
    void shouldReturnTypeofFunction() {
        assertEquals("function", runAndCapture("print(typeof print);"));
    }

    // ==================== 三元表达式 ====================

    @Test
    void shouldEvaluateTernary() {
        assertEquals("yes", runAndCapture("print(true ? \"yes\" : \"no\");"));
        assertEquals("no", runAndCapture("print(false ? \"yes\" : \"no\");"));
    }

    // ==================== 位运算 ====================

    @Test
    void shouldPerformBitwiseAnd() {
        assertEquals("0", runAndCapture("print(5 & 2);"));
    }

    @Test
    void shouldPerformBitwiseOr() {
        assertEquals("7", runAndCapture("print(5 | 2);"));
    }

    @Test
    void shouldPerformBitwiseXor() {
        assertEquals("7", runAndCapture("print(5 ^ 2);"));
    }

    @Test
    void shouldPerformLeftShift() {
        assertEquals("20", runAndCapture("print(5 << 2);"));
    }

    @Test
    void shouldPerformRightShift() {
        assertEquals("2", runAndCapture("print(10 >> 2);"));
    }

    @Test
    void shouldPerformUnsignedRightShift() {
        assertEquals("1073741821", runAndCapture("print(-10 >>> 2);"));
    }

    // ==================== print 多参数 ====================

    @Test
    void shouldPrintMultipleArguments() {
        assertEquals("1 2 3", runAndCapture("print(1, 2, 3);"));
    }

    // ==================== 整数格式化 ====================

    @Test
    void shouldPrintIntegerWithoutDecimal() {
        // 整数应该打印为 "42" 而不是 "42.0"
        assertEquals("42", runAndCapture("print(42);"));
    }

    @Test
    void shouldPrintFloat() {
        assertEquals("3.14", runAndCapture("print(3.14);"));
    }

    // ==================== truthiness ====================

    @Test
    void shouldTreatZeroAsFalsy() {
        assertEquals("falsy", runAndCapture("if (0) { print(\"truthy\"); } else { print(\"falsy\"); }"));
    }

    @Test
    void shouldTreatEmptyStringAsFalsy() {
        assertEquals("falsy", runAndCapture("if (\"\") { print(\"truthy\"); } else { print(\"falsy\"); }"));
    }

    @Test
    void shouldTreatNullAsFalsy() {
        assertEquals("falsy", runAndCapture("if (null) { print(\"truthy\"); } else { print(\"falsy\"); }"));
    }

    @Test
    void shouldTreatNonZeroAsTruthy() {
        assertEquals("truthy", runAndCapture("if (1) { print(\"truthy\"); } else { print(\"falsy\"); }"));
    }
}
