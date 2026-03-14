package com.lio.module;

import com.lio.ast.Stmt;
import com.lio.lexer.Lexer;
import com.lio.parser.Parser;
import com.lio.runtime.Environment;
import com.lio.runtime.Interpreter;
import com.lio.token.Token;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块加载器，负责加载、执行和缓存 Lio 模块文件
 */
public class ModuleLoader {

    /** 模块缓存：路径 -> 导出表 */
    private final Map<String, Map<String, Object>> moduleCache = new HashMap<>();
    /** 解释器引用 */
    private final Interpreter interpreter;

    public ModuleLoader(Interpreter interpreter) {
        this.interpreter = interpreter;
    }

    /**
     * 加载模块并返回其导出表
     *
     * @param modulePath 模块路径（import 语句中的字符串）
     * @param currentDir 当前文件所在目录，用于解析相对路径
     * @return 模块导出的符号表
     */
    public Map<String, Object> loadModule(String modulePath, Path currentDir) {
        // 解析模块文件的绝对路径
        Path resolved = resolveModulePath(modulePath, currentDir);
        String canonicalPath = resolved.toAbsolutePath().normalize().toString();

        // 检查缓存
        if (moduleCache.containsKey(canonicalPath)) {
            return moduleCache.get(canonicalPath);
        }

        // 读取模块源码
        String source;
        try {
            source = Files.readString(resolved);
        } catch (IOException e) {
            throw new RuntimeException("无法加载模块: " + resolved);
        }

        // 解析模块
        List<Token> tokens = new Lexer(source).scanTokens();
        List<Stmt> statements = new Parser(tokens).parse();

        // 在独立环境中执行模块，收集 export 的符号
        Environment moduleEnv = new Environment(interpreter.getGlobals());
        Map<String, Object> exports = new HashMap<>();

        for (Stmt stmt : statements) {
            if (stmt instanceof Stmt.ExportStmt exportStmt) {
                // 先执行 export 内部的声明
                executeInEnv(exportStmt.declaration(), moduleEnv);
                // 提取导出的符号名
                String exportName = getDeclarationName(exportStmt.declaration());
                if (exportName != null) {
                    exports.put(exportName, moduleEnv.get(exportName));
                }
            } else {
                executeInEnv(stmt, moduleEnv);
            }
        }

        // 缓存模块
        moduleCache.put(canonicalPath, exports);
        return exports;
    }

    /** 在指定环境中执行单条语句 */
    private void executeInEnv(Stmt stmt, Environment env) {
        interpreter.executeBlock(List.of(stmt), env);
    }

    /** 从声明语句中提取符号名 */
    private String getDeclarationName(Stmt stmt) {
        if (stmt instanceof Stmt.VarDeclaration decl) {
            return decl.name().lexeme();
        }
        if (stmt instanceof Stmt.FunctionDecl decl) {
            return decl.name().lexeme();
        }
        if (stmt instanceof Stmt.ClassDecl decl) {
            return decl.name().lexeme();
        }
        return null;
    }

    /** 解析模块路径：支持相对路径，自动补 .lio 后缀 */
    private Path resolveModulePath(String modulePath, Path currentDir) {
        // 自动补充 .lio 后缀
        if (!modulePath.endsWith(".lio")) {
            modulePath = modulePath + ".lio";
        }
        // 去掉字符串字面量的引号（如果有）
        Path target = Path.of(modulePath);
        if (!target.isAbsolute() && currentDir != null) {
            target = currentDir.resolve(target);
        }
        return target.normalize();
    }
}
