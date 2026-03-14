package com.lio;

import com.lio.ast.Stmt;
import com.lio.lexer.Lexer;
import com.lio.lexer.LexerException;
import com.lio.parser.Parser;
import com.lio.parser.ParserException;
import com.lio.runtime.Interpreter;
import com.lio.token.Token;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
            Path filePath = Path.of(path).toAbsolutePath().normalize();
            interpreter.setCurrentDir(filePath.getParent());
            String source = Files.readString(filePath);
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
            StringBuilder buffer = new StringBuilder();
            boolean multiLine = false;

            while (true) {
                System.out.print(multiLine ? "...> " : "lio> ");
                String line = reader.readLine();
                if (line == null || (!multiLine && line.equals("exit"))) break;
                if (!multiLine && line.isBlank()) continue;

                buffer.append(line).append("\n");

                // 检测括号是否闭合，未闭合则进入多行模式
                if (!isBracketsClosed(buffer.toString())) {
                    multiLine = true;
                    continue;
                }

                // 括号已闭合，执行代码
                String source = buffer.toString().trim();
                buffer.setLength(0);
                multiLine = false;

                try {
                    runRepl(source);
                } catch (LexerException e) {
                    System.err.println("词法错误: " + e.getMessage());
                } catch (ParserException e) {
                    System.err.println("语法错误: " + e.getMessage());
                } catch (RuntimeException e) {
                    System.err.println("运行错误: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("REPL 读取失败");
        }
    }

    /** REPL 模式执行：支持表达式自动打印和自动补分号 */
    private static void runRepl(String source) {
        // 先尝试原样解析执行
        try {
            List<Token> tokens = new Lexer(source).scanTokens();
            List<Stmt> stmts = new Parser(tokens).parse();
            Object result = interpreter.interpretRepl(stmts);
            if (result != null) {
                System.out.println(Interpreter.stringify(result));
            }
            return;
        } catch (ParserException ignored) {
            // 原样解析失败，尝试自动补分号
        }

        // 自动补分号后重试
        String patched = source.endsWith(";") ? source : source + ";";
        List<Token> tokens = new Lexer(patched).scanTokens();
        List<Stmt> stmts = new Parser(tokens).parse();
        Object result = interpreter.interpretRepl(stmts);
        if (result != null) {
            System.out.println(Interpreter.stringify(result));
        }
    }

    /** 执行源代码（文件模式），支持多错误报告 */
    private static void run(String source) {
        Lexer lexer = new Lexer(source);
        List<Token> tokens = lexer.scanTokens();
        Parser parser = new Parser(tokens);
        List<ParserException> errors = new ArrayList<>();
        List<Stmt> statements = parser.parseCollectingErrors(errors);

        if (!errors.isEmpty()) {
            for (ParserException err : errors) {
                System.err.println("语法错误: " + err.getMessage());
            }
            System.exit(1);
        }
        interpreter.interpret(statements);
    }

    /** 检测括号/花括号/方括号是否全部闭合 */
    private static boolean isBracketsClosed(String source) {
        int parens = 0;   // ()
        int braces = 0;   // {}
        int brackets = 0; // []
        boolean inString = false;
        char stringQuote = 0;

        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);

            // 跳过字符串内部的字符
            if (inString) {
                if (c == '\\' && i + 1 < source.length()) {
                    i++; // 跳过转义字符
                } else if (c == stringQuote) {
                    inString = false;
                }
                continue;
            }

            // 检测字符串起始
            if (c == '"' || c == '\'' || c == '`') {
                inString = true;
                stringQuote = c;
                continue;
            }

            // 跳过单行注释
            if (c == '/' && i + 1 < source.length() && source.charAt(i + 1) == '/') {
                while (i < source.length() && source.charAt(i) != '\n') i++;
                continue;
            }

            switch (c) {
                case '(' -> parens++;
                case ')' -> parens--;
                case '{' -> braces++;
                case '}' -> braces--;
                case '[' -> brackets++;
                case ']' -> brackets--;
            }
        }
        return parens <= 0 && braces <= 0 && brackets <= 0 && !inString;
    }
}
