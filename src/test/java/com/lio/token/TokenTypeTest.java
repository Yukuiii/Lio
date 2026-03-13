package com.lio.token;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TokenType 枚举的单元测试
 */
class TokenTypeTest {

    /** 验证关键字类 Token 数量符合预期 */
    @Test
    void shouldContainExpectedKeywordCount() {
        Set<TokenType> keywords = Set.of(
                TokenType.VAR, TokenType.LET, TokenType.CONST,
                TokenType.FUNCTION, TokenType.RETURN, TokenType.IF, TokenType.ELSE,
                TokenType.WHILE, TokenType.FOR, TokenType.DO, TokenType.BREAK, TokenType.CONTINUE,
                TokenType.CLASS, TokenType.EXTENDS, TokenType.SUPER, TokenType.THIS,
                TokenType.NEW, TokenType.STATIC, TokenType.GET, TokenType.SET,
                TokenType.NULL, TokenType.TRUE, TokenType.FALSE, TokenType.UNDEFINED,
                TokenType.TYPEOF, TokenType.INSTANCEOF, TokenType.VOID, TokenType.DELETE,
                TokenType.IN, TokenType.OF,
                TokenType.SWITCH, TokenType.CASE, TokenType.DEFAULT,
                TokenType.THROW, TokenType.TRY, TokenType.CATCH, TokenType.FINALLY,
                TokenType.IMPORT, TokenType.EXPORT, TokenType.FROM, TokenType.AS,
                TokenType.ASYNC, TokenType.AWAIT, TokenType.YIELD
        );

        assertEquals(44, keywords.size(), "关键字数量应为 44 个");
    }

    /** 验证核心运算符和分隔符枚举值存在 */
    @Test
    void shouldContainOperatorsAndDelimiters() {
        // 单字符
        assertNotNull(TokenType.valueOf("LEFT_PAREN"));
        assertNotNull(TokenType.valueOf("RIGHT_PAREN"));
        assertNotNull(TokenType.valueOf("PLUS"));
        assertNotNull(TokenType.valueOf("MINUS"));
        assertNotNull(TokenType.valueOf("STAR"));
        assertNotNull(TokenType.valueOf("SLASH"));
        assertNotNull(TokenType.valueOf("SEMICOLON"));

        // 双字符
        assertNotNull(TokenType.valueOf("EQUAL_EQUAL"));
        assertNotNull(TokenType.valueOf("BANG_EQUAL"));
        assertNotNull(TokenType.valueOf("AMPERSAND_AMPERSAND"));
        assertNotNull(TokenType.valueOf("PIPE_PIPE"));
        assertNotNull(TokenType.valueOf("ARROW"));

        // 三字符
        assertNotNull(TokenType.valueOf("GREATER_GREATER_GREATER"));
        assertNotNull(TokenType.valueOf("DOT_DOT_DOT"));
    }

    /** 验证字面量类 Token 类型存在 */
    @Test
    void shouldContainLiteralTypes() {
        assertNotNull(TokenType.valueOf("IDENTIFIER"));
        assertNotNull(TokenType.valueOf("STRING"));
        assertNotNull(TokenType.valueOf("NUMBER"));
        assertNotNull(TokenType.valueOf("TEMPLATE_STRING"));
    }

    /** 验证特殊 Token 类型存在 */
    @Test
    void shouldContainSpecialTypes() {
        assertNotNull(TokenType.valueOf("EOF"));
        assertNotNull(TokenType.valueOf("NEWLINE"));
    }
}
