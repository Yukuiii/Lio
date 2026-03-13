package com.lio.token;

/**
 * 表示词法分析产生的单个 Token，包含类型、原始文本、字面量值和位置信息
 */
public record Token(
        TokenType type,
        String lexeme,
        Object literal,
        int line,
        int column
) {
    /**
     * 创建无字面量值的 Token
     */
    public Token(TokenType type, String lexeme, int line, int column) {
        this(type, lexeme, null, line, column);
    }

    @Override
    public String toString() {
        if (literal != null) {
            return "Token{%s '%s' = %s @ %d:%d}".formatted(type, lexeme, literal, line, column);
        }
        return "Token{%s '%s' @ %d:%d}".formatted(type, lexeme, line, column);
    }
}
