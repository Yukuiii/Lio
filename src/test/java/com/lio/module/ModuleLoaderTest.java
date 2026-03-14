package com.lio.module;

import com.lio.runtime.Interpreter;
import com.lio.runtime.LioOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 模块加载器的单元测试
 */
class ModuleLoaderTest {

    @TempDir
    Path tempDir;

    private ByteArrayOutputStream stdoutBuffer;
    private Interpreter interpreter;

    @BeforeEach
    void setUp() {
        stdoutBuffer = new ByteArrayOutputStream();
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
            public void write(String text) {}
            @Override
            public void writeln(String text) {}
            @Override
            public void writeBytes(byte[] data) {}
        };
        interpreter = new Interpreter(stdout, stderr);
    }

    /** 辅助方法：写文件并执行主模块 */
    private String runModule(String mainSource, String... moduleFiles) throws Exception {
        // moduleFiles 成对出现：文件名, 内容, 文件名, 内容...
        for (int i = 0; i < moduleFiles.length; i += 2) {
            Files.writeString(tempDir.resolve(moduleFiles[i]), moduleFiles[i + 1]);
        }
        Files.writeString(tempDir.resolve("main.lio"), mainSource);

        interpreter.setCurrentDir(tempDir);
        String source = Files.readString(tempDir.resolve("main.lio"));
        var tokens = new com.lio.lexer.Lexer(source).scanTokens();
        var stmts = new com.lio.parser.Parser(tokens).parse();
        interpreter.interpret(stmts);
        return stdoutBuffer.toString(StandardCharsets.UTF_8).trim();
    }

    @Test
    void shouldImportExportedFunction() throws Exception {
        String result = runModule(
                "import { add } from \"./math\";\nprint(add(1, 2));",
                "math.lio", "export function add(a, b) { return a + b; }"
        );
        assertEquals("3", result);
    }

    @Test
    void shouldImportExportedVariable() throws Exception {
        String result = runModule(
                "import { PI } from \"./constants\";\nprint(PI);",
                "constants.lio", "export var PI = 3.14;"
        );
        assertEquals("3.14", result);
    }

    @Test
    void shouldImportExportedClass() throws Exception {
        String result = runModule(
                "import { Greeter } from \"./greeter\";\nvar g = new Greeter();\nprint(g.hello());",
                "greeter.lio", "export class Greeter { hello() { return \"hi\"; } }"
        );
        assertEquals("hi", result);
    }

    @Test
    void shouldImportWithAlias() throws Exception {
        String result = runModule(
                "import { add as plus } from \"./math\";\nprint(plus(10, 20));",
                "math.lio", "export function add(a, b) { return a + b; }"
        );
        assertEquals("30", result);
    }

    @Test
    void shouldImportMultipleSymbols() throws Exception {
        String result = runModule(
                "import { add, sub } from \"./math\";\nprint(add(5, 3));\nprint(sub(5, 3));",
                "math.lio", "export function add(a, b) { return a + b; }\nexport function sub(a, b) { return a - b; }"
        );
        assertEquals("8\n2", result);
    }

    @Test
    void shouldCacheModuleOnRepeatedImport() throws Exception {
        // 同一模块多次 import 应使用缓存，不重复执行
        String result = runModule(
                "import { x } from \"./mod\";\nimport { x } from \"./mod\";\nprint(x);",
                "mod.lio", "export var x = 42;"
        );
        assertEquals("42", result);
    }

    @Test
    void shouldAutoAppendLioExtension() throws Exception {
        // import 路径不带 .lio 后缀应自动补全
        String result = runModule(
                "import { val } from \"./data\";\nprint(val);",
                "data.lio", "export var val = \"hello\";"
        );
        assertEquals("hello", result);
    }

    @Test
    void shouldThrowOnUndefinedExport() throws Exception {
        assertThrows(RuntimeException.class, () -> runModule(
                "import { notExist } from \"./mod\";",
                "mod.lio", "export var x = 1;"
        ));
    }

    @Test
    void shouldThrowOnMissingModule() {
        assertThrows(RuntimeException.class, () -> runModule(
                "import { x } from \"./nonexistent\";"
        ));
    }
}
