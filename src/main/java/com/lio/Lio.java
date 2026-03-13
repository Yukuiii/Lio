package com.lio;

import com.lio.ast.Stmt;
import com.lio.lexer.Lexer;
import com.lio.parser.Parser;
import com.lio.runtime.Interpreter;
import com.lio.token.Token;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Lio 解释器主入口，支持 REPL 交互模式和文件执行
 */
public class Lio {

    private static final Interpreter interpreter = new Interpreter();

    public static void main(String[] args) {
        if (args.length > 1) {
            System.out.println("用法: lio [script]");
            System.exit(1);
        }
        if (args.length == 1) {
            runFile(args[0]);
        } else {
            runRepl();
        }
    }

    /** 执行文件 */
    private static void runFile(String path) {
        try {
            String source = Files.readString(Path.of(path));
            run(source);
        } catch (IOException e) {
            System.err.println("无法读取文件: " + path);
            System.exit(1);
        }
    }

    /** 启动 REPL 交互模式 */
    private static void runRepl() {
        System.out.println("Lio v1.0.0 - 输入 'exit' 退出");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            while (true) {
                System.out.print("lio> ");
                String line = reader.readLine();
                if (line == null || line.equals("exit")) break;
                if (line.isBlank()) continue;
                try {
                    run(line);
                } catch (Exception e) {
                    System.err.println("错误: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("REPL 读取失败");
        }
    }

    /** 执行源代码 */
    private static void run(String source) {
        Lexer lexer = new Lexer(source);
        List<Token> tokens = lexer.scanTokens();
        Parser parser = new Parser(tokens);
        List<Stmt> statements = parser.parse();
        interpreter.interpret(statements);
    }
}
