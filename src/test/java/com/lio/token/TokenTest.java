package com.lio.token;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Token record 的单元测试
 */
class TokenTest {

    /** 验证完整构造器字段访问 */
    @Test
    void shouldAccessAllFields() {
        Token token = new Token(TokenType.NUMBER, "42", 42.0, 1, 5);

        assertEquals(TokenType.NUMBER, token.type());
        assertEquals("42", token.lexeme());
        assertEquals(42.0, token.literal());
        assertEquals(1, token.line());
        assertEquals(5, token.column());
    }

    /** 验证简化构造器（无字面量值） */
    @Test
    void shouldCreateTokenWithoutLiteral() {
        Token token = new Token(TokenType.PLUS, "+", 3, 10);

        assertEquals(TokenType.PLUS, token.type());
        assertEquals("+", token.lexeme());
        assertNull(token.literal());
        assertEquals(3, token.line());
        assertEquals(10, token.column());
    }

    /** 验证带字面量值的 toString 输出 */
    @Test
    void shouldFormatToStringWithLiteral() {
        Token token = new Token(TokenType.STRING, "\"hello\"", "hello", 2, 1);

        String result = token.toString();
        assertTrue(result.contains("STRING"));
        assertTrue(result.contains("\"hello\""));
        assertTrue(result.contains("hello"));
        assertTrue(result.contains("2:1"));
    }

    /** 验证无字面量值的 toString 输出 */
    @Test
    void shouldFormatToStringWithoutLiteral() {
        Token token = new Token(TokenType.SEMICOLON, ";", 5, 20);

        String result = token.toString();
        assertTrue(result.contains("SEMICOLON"));
        assertTrue(result.contains(";"));
        assertTrue(result.contains("5:20"));
        assertFalse(result.contains("null"));
    }

    /** 验证 record 的 equals 语义 */
    @Test
    void shouldSupportValueEquality() {
        Token a = new Token(TokenType.IDENTIFIER, "foo", null, 1, 1);
        Token b = new Token(TokenType.IDENTIFIER, "foo", null, 1, 1);
        Token c = new Token(TokenType.IDENTIFIER, "bar", null, 1, 1);

        assertEquals(a, b);
        assertNotEquals(a, c);
    }

    /** 验证 record 的 hashCode 一致性 */
    @Test
    void shouldHaveConsistentHashCode() {
        Token a = new Token(TokenType.LET, "let", null, 1, 1);
        Token b = new Token(TokenType.LET, "let", null, 1, 1);

        assertEquals(a.hashCode(), b.hashCode());
    }
}
