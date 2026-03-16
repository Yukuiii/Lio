package com.lio.lexer;

import com.lio.token.Token;
import com.lio.token.TokenType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 词法分析器，将源代码字符串扫描为 Token 序列
 */
public class Lexer {

    private final String source;
    private final List<Token> tokens = new ArrayList<>();

    /** 当前 Token 的起始位置 */
    private int start = 0;
    /** 扫描指针的当前位置 */
    private int current = 0;
    /** 当前行号（从 1 开始） */
    private int line = 1;
    /** 当前列号（从 1 开始） */
    private int column = 1;
    /** 当前 Token 起始时的列号 */
    private int startColumn = 1;

    /** 关键字查找表 */
    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();

    static {
        KEYWORDS.put("var", TokenType.VAR);
        KEYWORDS.put("let", TokenType.LET);
        KEYWORDS.put("const", TokenType.CONST);
        KEYWORDS.put("function", TokenType.FUNCTION);
        KEYWORDS.put("return", TokenType.RETURN);
        KEYWORDS.put("if", TokenType.IF);
        KEYWORDS.put("else", TokenType.ELSE);
        KEYWORDS.put("while", TokenType.WHILE);
        KEYWORDS.put("for", TokenType.FOR);
        KEYWORDS.put("do", TokenType.DO);
        KEYWORDS.put("break", TokenType.BREAK);
        KEYWORDS.put("continue", TokenType.CONTINUE);
        KEYWORDS.put("class", TokenType.CLASS);
        KEYWORDS.put("extends", TokenType.EXTENDS);
        KEYWORDS.put("super", TokenType.SUPER);
        KEYWORDS.put("this", TokenType.THIS);
        KEYWORDS.put("new", TokenType.NEW);
        KEYWORDS.put("static", TokenType.STATIC);
        KEYWORDS.put("get", TokenType.GET);
        KEYWORDS.put("set", TokenType.SET);
        KEYWORDS.put("null", TokenType.NULL);
        KEYWORDS.put("true", TokenType.TRUE);
        KEYWORDS.put("false", TokenType.FALSE);
        KEYWORDS.put("undefined", TokenType.UNDEFINED);
        KEYWORDS.put("typeof", TokenType.TYPEOF);
        KEYWORDS.put("instanceof", TokenType.INSTANCEOF);
        KEYWORDS.put("void", TokenType.VOID);
        KEYWORDS.put("delete", TokenType.DELETE);
        KEYWORDS.put("in", TokenType.IN);
        KEYWORDS.put("of", TokenType.OF);
        KEYWORDS.put("switch", TokenType.SWITCH);
        KEYWORDS.put("case", TokenType.CASE);
        KEYWORDS.put("default", TokenType.DEFAULT);
        KEYWORDS.put("throw", TokenType.THROW);
        KEYWORDS.put("try", TokenType.TRY);
        KEYWORDS.put("catch", TokenType.CATCH);
        KEYWORDS.put("finally", TokenType.FINALLY);
        KEYWORDS.put("import", TokenType.IMPORT);
        KEYWORDS.put("export", TokenType.EXPORT);
        KEYWORDS.put("from", TokenType.FROM);
        KEYWORDS.put("as", TokenType.AS);
        KEYWORDS.put("async", TokenType.ASYNC);
        KEYWORDS.put("await", TokenType.AWAIT);
        KEYWORDS.put("yield", TokenType.YIELD);
    }

    public Lexer(String source) {
        this.source = source;
    }

    /** 扫描全部源码，返回 Token 列表（末尾含 EOF） */
    public List<Token> scanTokens() {
        while (!isAtEnd()) {
            start = current;
            startColumn = column;
            scanToken();
        }
        tokens.add(new Token(TokenType.EOF, "", line, column));
        return tokens;
    }

    /** 扫描单个 Token */
    private void scanToken() {
        char c = advance();
        switch (c) {
            // 单字符 Token
            case '(' -> addToken(TokenType.LEFT_PAREN);
            case ')' -> addToken(TokenType.RIGHT_PAREN);
            case '{' -> addToken(TokenType.LEFT_BRACE);
            case '}' -> addToken(TokenType.RIGHT_BRACE);
            case '[' -> addToken(TokenType.LEFT_BRACKET);
            case ']' -> addToken(TokenType.RIGHT_BRACKET);
            case ',' -> addToken(TokenType.COMMA);
            case ';' -> addToken(TokenType.SEMICOLON);
            case ':' -> addToken(TokenType.COLON);
            case '~' -> addToken(TokenType.TILDE);
            case '?' -> addToken(TokenType.QUESTION);
            case '^' -> addToken(TokenType.CARET);

            // 可能多字符的运算符
            case '+' -> {
                if (match('+')) addToken(TokenType.PLUS_PLUS);
                else if (match('=')) addToken(TokenType.PLUS_EQUAL);
                else addToken(TokenType.PLUS);
            }
            case '-' -> {
                if (match('-')) addToken(TokenType.MINUS_MINUS);
                else if (match('=')) addToken(TokenType.MINUS_EQUAL);
                else addToken(TokenType.MINUS);
            }
            case '*' -> addToken(match('=') ? TokenType.STAR_EQUAL : TokenType.STAR);
            case '%' -> addToken(match('=') ? TokenType.PERCENT_EQUAL : TokenType.PERCENT);
            case '!' -> addToken(match('=') ? TokenType.BANG_EQUAL : TokenType.BANG);
            case '=' -> {
                if (match('=')) addToken(TokenType.EQUAL_EQUAL);
                else if (match('>')) addToken(TokenType.ARROW);
                else addToken(TokenType.EQUAL);
            }
            case '<' -> {
                if (match('=')) addToken(TokenType.LESS_EQUAL);
                else if (match('<')) addToken(TokenType.LESS_LESS);
                else addToken(TokenType.LESS);
            }
            case '>' -> {
                if (match('=')) {
                    addToken(TokenType.GREATER_EQUAL);
                } else if (match('>')) {
                    // >> 或 >>>
                    if (match('>')) addToken(TokenType.GREATER_GREATER_GREATER);
                    else addToken(TokenType.GREATER_GREATER);
                } else {
                    addToken(TokenType.GREATER);
                }
            }
            case '&' -> addToken(match('&') ? TokenType.AMPERSAND_AMPERSAND : TokenType.AMPERSAND);
            case '|' -> addToken(match('|') ? TokenType.PIPE_PIPE : TokenType.PIPE);

            // 点号：. 或 ...
            case '.' -> {
                if (peek() == '.' && peekNext() == '.') {
                    advance(); // 消耗第二个 .
                    advance(); // 消耗第三个 .
                    addToken(TokenType.DOT_DOT_DOT);
                } else {
                    addToken(TokenType.DOT);
                }
            }

            // 斜杠：/ 或 // 注释 或 /* */ 注释 或 /=
            case '/' -> {
                if (match('/')) {
                    singleLineComment();
                } else if (match('*')) {
                    blockComment();
                } else if (match('=')) {
                    addToken(TokenType.SLASH_EQUAL);
                } else {
                    addToken(TokenType.SLASH);
                }
            }

            // 字符串字面量
            case '"', '\'' -> string(c);

            // 模板字符串
            case '`' -> templateString();

            // 空白符
            case ' ', '\t', '\r' -> {} // 跳过

            // 换行
            case '\n' -> newLine();

            default -> {
                if (isDigit(c)) {
                    number();
                } else if (isAlpha(c)) {
                    identifier();
                } else {
                    throw new LexerException("非法字符: '" + c + "'", line, startColumn);
                }
            }
        }
    }

    // ==================== 复合 Token 扫描方法 ====================

    /** 扫描字符串字面量（支持转义符） */
    private void string(char quote) {
        StringBuilder value = new StringBuilder();
        while (!isAtEnd() && peek() != quote) {
            if (peek() == '\n') newLine();
            if (peek() == '\\') {
                advance(); // 消耗反斜杠
                if (isAtEnd()) throw new LexerException("未终止的字符串", line, startColumn);
                // 处理转义字符
                value.append(escapeChar(advance()));
            } else {
                value.append(advance());
            }
        }
        if (isAtEnd()) {
            throw new LexerException("未终止的字符串", line, startColumn);
        }
        advance(); // 消耗闭合引号
        addToken(TokenType.STRING, value.toString());
    }

    /** 扫描模板字符串（支持 ${expr} 插值） */
    private void templateString() {
        StringBuilder value = new StringBuilder();

        while (!isAtEnd() && peek() != '`') {
            if (peek() == '\n') newLine();
            // 检测 ${
            if (peek() == '$' && peekNext() == '{') {
                // 产生 HEAD token
                addToken(TokenType.TEMPLATE_HEAD, value.toString());
                advance(); // 消耗 $
                advance(); // 消耗 {
                templateBraceDepth = 1;
                // 扫描插值内部表达式的 tokens，直到匹配的 }
                scanInterpolation();
                value = new StringBuilder();
                // 继续扫描后续部分
                start = current;
                startColumn = column;
                while (!isAtEnd() && peek() != '`') {
                    if (peek() == '\n') newLine();
                    if (peek() == '$' && peekNext() == '{') {
                        // 产生 MIDDLE token
                        addToken(TokenType.TEMPLATE_MIDDLE, value.toString());
                        advance(); // 消耗 $
                        advance(); // 消耗 {
                        templateBraceDepth = 1;
                        scanInterpolation();
                        value = new StringBuilder();
                        start = current;
                        startColumn = column;
                        continue;
                    }
                    if (peek() == '\\') {
                        advance();
                        if (isAtEnd()) throw new LexerException("未终止的模板字符串", line, startColumn);
                        value.append(escapeChar(advance()));
                    } else {
                        value.append(advance());
                    }
                }
                if (isAtEnd()) {
                    throw new LexerException("未终止的模板字符串", line, startColumn);
                }
                advance(); // 消耗闭合反引号
                addToken(TokenType.TEMPLATE_TAIL, value.toString());
                return;
            }
            if (peek() == '\\') {
                advance();
                if (isAtEnd()) throw new LexerException("未终止的模板字符串", line, startColumn);
                value.append(escapeChar(advance()));
            } else {
                value.append(advance());
            }
        }
        if (isAtEnd()) {
            throw new LexerException("未终止的模板字符串", line, startColumn);
        }
        advance(); // 消耗闭合反引号
        // 无插值的纯模板字符串
        addToken(TokenType.TEMPLATE_STRING, value.toString());
    }

    /** 扫描模板字符串插值中的 token（花括号平衡计数） */
    private int templateBraceDepth = 0;

    private void scanInterpolation() {
        while (!isAtEnd() && templateBraceDepth > 0) {
            start = current;
            startColumn = column;
            char c = peek();
            if (c == '}') {
                templateBraceDepth--;
                if (templateBraceDepth == 0) {
                    advance(); // 消耗闭合 }，不产生 token
                    return;
                }
            } else if (c == '{') {
                templateBraceDepth++;
            }
            // 正常扫描一个 token
            scanToken();
        }
        if (templateBraceDepth > 0) {
            throw new LexerException("未终止的模板字符串插值", line, startColumn);
        }
    }

    /** 扫描数字字面量（整数/浮点/十六进制） */
    private void number() {
        // 十六进制 0x...
        if (source.charAt(start) == '0' && !isAtEnd() && (peek() == 'x' || peek() == 'X')) {
            advance(); // 消耗 x
            if (!isAtEnd() && isHexDigit(peek())) {
                while (!isAtEnd() && isHexDigit(peek())) advance();
                String hex = source.substring(start + 2, current); // 去掉 0x 前缀
                addToken(TokenType.NUMBER, Long.parseLong(hex, 16));
            } else {
                throw new LexerException("无效的十六进制数字", line, startColumn);
            }
            return;
        }

        // 整数部分
        while (!isAtEnd() && isDigit(peek())) advance();

        // 小数部分
        if (!isAtEnd() && peek() == '.' && isDigit(peekNext())) {
            advance(); // 消耗 .
            while (!isAtEnd() && isDigit(peek())) advance();
        }

        // 科学计数法 e/E
        if (!isAtEnd() && (peek() == 'e' || peek() == 'E')) {
            advance(); // 消耗 e
            if (!isAtEnd() && (peek() == '+' || peek() == '-')) advance(); // 可选符号
            if (!isAtEnd() && isDigit(peek())) {
                while (!isAtEnd() && isDigit(peek())) advance();
            } else {
                throw new LexerException("无效的科学计数法", line, startColumn);
            }
        }

        addToken(TokenType.NUMBER, Double.parseDouble(source.substring(start, current)));
    }

    /** 扫描标识符或关键字 */
    private void identifier() {
        while (!isAtEnd() && isAlphaNumeric(peek())) advance();
        String text = source.substring(start, current);
        TokenType type = KEYWORDS.getOrDefault(text, TokenType.IDENTIFIER);
        addToken(type);
    }

    /** 单行注释，消耗至行尾 */
    private void singleLineComment() {
        while (!isAtEnd() && peek() != '\n') advance();
    }

    /** 多行注释 */
    private void blockComment() {
        while (!isAtEnd()) {
            if (peek() == '\n') newLine();
            if (peek() == '*' && peekNext() == '/') {
                advance(); // 消耗 *
                advance(); // 消耗 /
                return;
            }
            advance();
        }
        throw new LexerException("未终止的块注释", line, startColumn);
    }

    // ==================== 辅助方法 ====================

    /** 处理转义字符 */
    private char escapeChar(char c) {
        return switch (c) {
            case 'n' -> '\n';
            case 't' -> '\t';
            case 'r' -> '\r';
            case '\\' -> '\\';
            case '\'' -> '\'';
            case '"' -> '"';
            case '`' -> '`';
            case '0' -> '\0';
            default -> c;
        };
    }

    /** 消耗当前字符并前进 */
    private char advance() {
        char c = source.charAt(current++);
        column++;
        return c;
    }

    /** 条件性消耗：当前字符匹配则前进 */
    private boolean match(char expected) {
        if (isAtEnd() || source.charAt(current) != expected) return false;
        current++;
        column++;
        return true;
    }

    /** 查看当前字符（不消耗） */
    private char peek() {
        if (isAtEnd()) return '\0';
        return source.charAt(current);
    }

    /** 查看下一个字符（不消耗） */
    private char peekNext() {
        if (current + 1 >= source.length()) return '\0';
        return source.charAt(current + 1);
    }

    /** 是否已到源码末尾 */
    private boolean isAtEnd() {
        return current >= source.length();
    }

    /** 换行处理 */
    private void newLine() {
        line++;
        column = 0; // advance() 会立刻 +1，所以这里设 0
    }

    /** 添加无字面量值的 Token */
    private void addToken(TokenType type) {
        String text = source.substring(start, current);
        tokens.add(new Token(type, text, line, startColumn));
    }

    /** 添加带字面量值的 Token */
    private void addToken(TokenType type, Object literal) {
        String text = source.substring(start, current);
        tokens.add(new Token(type, text, literal, line, startColumn));
    }

    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private boolean isHexDigit(char c) {
        return isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_' || c == '$';
    }

    private boolean isAlphaNumeric(char c) {
        return isAlpha(c) || isDigit(c);
    }
}
