package com.lio.lexer;

import com.lio.token.Token;
import com.lio.token.TokenType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 词法分析器的单元测试
 */
class LexerTest {

    /** 辅助方法：扫描源码并返回 Token 列表（不含 EOF） */
    private List<Token> scan(String source) {
        List<Token> tokens = new Lexer(source).scanTokens();
        // 去掉末尾 EOF
        return tokens.subList(0, tokens.size() - 1);
    }

    /** 辅助方法：扫描源码并返回完整 Token 列表（含 EOF） */
    private List<Token> scanFull(String source) {
        return new Lexer(source).scanTokens();
    }

    // ==================== 单字符 Token ====================

    @Test
    void shouldScanSingleCharTokens() {
        List<Token> tokens = scan("( ) { } [ ] , . ; : ~ ? ^");
        TokenType[] expected = {
                TokenType.LEFT_PAREN, TokenType.RIGHT_PAREN,
                TokenType.LEFT_BRACE, TokenType.RIGHT_BRACE,
                TokenType.LEFT_BRACKET, TokenType.RIGHT_BRACKET,
                TokenType.COMMA, TokenType.DOT, TokenType.SEMICOLON,
                TokenType.COLON, TokenType.TILDE, TokenType.QUESTION,
                TokenType.CARET
        };
        assertEquals(expected.length, tokens.size());
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], tokens.get(i).type());
        }
    }

    @Test
    void shouldScanArithmeticOperators() {
        List<Token> tokens = scan("+ - * / %");
        assertEquals(TokenType.PLUS, tokens.get(0).type());
        assertEquals(TokenType.MINUS, tokens.get(1).type());
        assertEquals(TokenType.STAR, tokens.get(2).type());
        assertEquals(TokenType.SLASH, tokens.get(3).type());
        assertEquals(TokenType.PERCENT, tokens.get(4).type());
    }

    // ==================== 双字符/三字符运算符 ====================

    @Test
    void shouldScanCompoundOperators() {
        List<Token> tokens = scan("++ -- += -= *= /= %=");
        assertEquals(TokenType.PLUS_PLUS, tokens.get(0).type());
        assertEquals(TokenType.MINUS_MINUS, tokens.get(1).type());
        assertEquals(TokenType.PLUS_EQUAL, tokens.get(2).type());
        assertEquals(TokenType.MINUS_EQUAL, tokens.get(3).type());
        assertEquals(TokenType.STAR_EQUAL, tokens.get(4).type());
        assertEquals(TokenType.SLASH_EQUAL, tokens.get(5).type());
        assertEquals(TokenType.PERCENT_EQUAL, tokens.get(6).type());
    }

    @Test
    void shouldScanComparisonOperators() {
        List<Token> tokens = scan("== != < <= > >=");
        assertEquals(TokenType.EQUAL_EQUAL, tokens.get(0).type());
        assertEquals(TokenType.BANG_EQUAL, tokens.get(1).type());
        assertEquals(TokenType.LESS, tokens.get(2).type());
        assertEquals(TokenType.LESS_EQUAL, tokens.get(3).type());
        assertEquals(TokenType.GREATER, tokens.get(4).type());
        assertEquals(TokenType.GREATER_EQUAL, tokens.get(5).type());
    }

    @Test
    void shouldScanLogicalOperators() {
        List<Token> tokens = scan("&& || ! =>");
        assertEquals(TokenType.AMPERSAND_AMPERSAND, tokens.get(0).type());
        assertEquals(TokenType.PIPE_PIPE, tokens.get(1).type());
        assertEquals(TokenType.BANG, tokens.get(2).type());
        assertEquals(TokenType.ARROW, tokens.get(3).type());
    }

    @Test
    void shouldScanBitwiseOperators() {
        List<Token> tokens = scan("& | ^ << >> >>>");
        assertEquals(TokenType.AMPERSAND, tokens.get(0).type());
        assertEquals(TokenType.PIPE, tokens.get(1).type());
        assertEquals(TokenType.CARET, tokens.get(2).type());
        assertEquals(TokenType.LESS_LESS, tokens.get(3).type());
        assertEquals(TokenType.GREATER_GREATER, tokens.get(4).type());
        assertEquals(TokenType.GREATER_GREATER_GREATER, tokens.get(5).type());
    }

    @Test
    void shouldScanTripleDot() {
        List<Token> tokens = scan("...");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.DOT_DOT_DOT, tokens.get(0).type());
    }

    // ==================== 字符串字面量 ====================

    @Test
    void shouldScanDoubleQuotedString() {
        List<Token> tokens = scan("\"hello world\"");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.STRING, tokens.get(0).type());
        assertEquals("hello world", tokens.get(0).literal());
    }

    @Test
    void shouldScanSingleQuotedString() {
        List<Token> tokens = scan("'hello'");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.STRING, tokens.get(0).type());
        assertEquals("hello", tokens.get(0).literal());
    }

    @Test
    void shouldScanStringWithEscapeCharacters() {
        List<Token> tokens = scan("\"hello\\nworld\\t!\"");
        assertEquals("hello\nworld\t!", tokens.get(0).literal());
    }

    @Test
    void shouldScanStringWithEscapedQuotes() {
        List<Token> tokens = scan("\"she said \\\"hi\\\"\"");
        assertEquals("she said \"hi\"", tokens.get(0).literal());
    }

    @Test
    void shouldThrowOnUnterminatedString() {
        assertThrows(LexerException.class, () -> scan("\"hello"));
    }

    // ==================== 模板字符串 ====================

    @Test
    void shouldScanTemplateString() {
        List<Token> tokens = scan("`hello template`");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.TEMPLATE_STRING, tokens.get(0).type());
        assertEquals("hello template", tokens.get(0).literal());
    }

    @Test
    void shouldThrowOnUnterminatedTemplateString() {
        assertThrows(LexerException.class, () -> scan("`unterminated"));
    }

    // ==================== 数字字面量 ====================

    @Test
    void shouldScanInteger() {
        List<Token> tokens = scan("42");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.NUMBER, tokens.get(0).type());
        assertEquals(42.0, tokens.get(0).literal());
    }

    @Test
    void shouldScanFloat() {
        List<Token> tokens = scan("3.14");
        assertEquals(1, tokens.size());
        assertEquals(3.14, tokens.get(0).literal());
    }

    @Test
    void shouldScanScientificNotation() {
        List<Token> tokens = scan("1e10");
        assertEquals(1e10, tokens.get(0).literal());

        tokens = scan("2.5E-3");
        assertEquals(2.5E-3, tokens.get(0).literal());

        tokens = scan("1e+5");
        assertEquals(1e+5, tokens.get(0).literal());
    }

    @Test
    void shouldScanHexNumber() {
        List<Token> tokens = scan("0xFF");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.NUMBER, tokens.get(0).type());
        assertEquals(255L, tokens.get(0).literal());
    }

    @Test
    void shouldScanHexLowerCase() {
        List<Token> tokens = scan("0x1a");
        assertEquals(26L, tokens.get(0).literal());
    }

    // ==================== 标识符和关键字 ====================

    @Test
    void shouldScanIdentifier() {
        List<Token> tokens = scan("myVar _private $dollar");
        assertEquals(3, tokens.size());
        assertEquals(TokenType.IDENTIFIER, tokens.get(0).type());
        assertEquals("myVar", tokens.get(0).lexeme());
        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
        assertEquals("_private", tokens.get(1).lexeme());
        assertEquals(TokenType.IDENTIFIER, tokens.get(2).type());
        assertEquals("$dollar", tokens.get(2).lexeme());
    }

    @Test
    void shouldScanKeywords() {
        List<Token> tokens = scan("var let const function return if else while for");
        assertEquals(TokenType.VAR, tokens.get(0).type());
        assertEquals(TokenType.LET, tokens.get(1).type());
        assertEquals(TokenType.CONST, tokens.get(2).type());
        assertEquals(TokenType.FUNCTION, tokens.get(3).type());
        assertEquals(TokenType.RETURN, tokens.get(4).type());
        assertEquals(TokenType.IF, tokens.get(5).type());
        assertEquals(TokenType.ELSE, tokens.get(6).type());
        assertEquals(TokenType.WHILE, tokens.get(7).type());
        assertEquals(TokenType.FOR, tokens.get(8).type());
    }

    @Test
    void shouldScanOOPKeywords() {
        List<Token> tokens = scan("class extends super this new");
        assertEquals(TokenType.CLASS, tokens.get(0).type());
        assertEquals(TokenType.EXTENDS, tokens.get(1).type());
        assertEquals(TokenType.SUPER, tokens.get(2).type());
        assertEquals(TokenType.THIS, tokens.get(3).type());
        assertEquals(TokenType.NEW, tokens.get(4).type());
    }

    @Test
    void shouldScanValueKeywords() {
        List<Token> tokens = scan("null true false undefined");
        assertEquals(TokenType.NULL, tokens.get(0).type());
        assertEquals(TokenType.TRUE, tokens.get(1).type());
        assertEquals(TokenType.FALSE, tokens.get(2).type());
        assertEquals(TokenType.UNDEFINED, tokens.get(3).type());
    }

    @Test
    void shouldDistinguishKeywordFromIdentifier() {
        List<Token> tokens = scan("variable letName constant");
        // 这些不是关键字，应该是标识符
        assertEquals(TokenType.IDENTIFIER, tokens.get(0).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(2).type());
    }

    // ==================== 注释 ====================

    @Test
    void shouldSkipSingleLineComment() {
        List<Token> tokens = scan("var x; // this is a comment\nvar y;");
        // var x ; var y ; = 6 个 Token
        assertEquals(6, tokens.size());
        assertEquals(TokenType.VAR, tokens.get(0).type());
        assertEquals(TokenType.VAR, tokens.get(3).type());
    }

    @Test
    void shouldSkipBlockComment() {
        List<Token> tokens = scan("var x; /* block\ncomment */ var y;");
        assertEquals(6, tokens.size());
    }

    @Test
    void shouldThrowOnUnterminatedBlockComment() {
        assertThrows(LexerException.class, () -> scan("/* unterminated"));
    }

    // ==================== 行号/列号追踪 ====================

    @Test
    void shouldTrackLineNumbers() {
        List<Token> tokens = scan("var x;\nvar y;");
        assertEquals(1, tokens.get(0).line()); // var
        assertEquals(1, tokens.get(2).line()); // ;
        assertEquals(2, tokens.get(3).line()); // var (第二行)
    }

    @Test
    void shouldTrackColumnNumbers() {
        List<Token> tokens = scan("var x = 1;");
        assertEquals(1, tokens.get(0).column()); // var
        assertEquals(5, tokens.get(1).column()); // x
        assertEquals(7, tokens.get(2).column()); // =
        assertEquals(9, tokens.get(3).column()); // 1
    }

    // ==================== 空白符处理 ====================

    @Test
    void shouldSkipWhitespace() {
        List<Token> tokens = scan("  \t  var  \t  x  \t  ");
        assertEquals(2, tokens.size());
        assertEquals(TokenType.VAR, tokens.get(0).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
    }

    @Test
    void shouldProduceEOFForEmptySource() {
        List<Token> tokens = scanFull("");
        assertEquals(1, tokens.size());
        assertEquals(TokenType.EOF, tokens.get(0).type());
    }

    // ==================== 错误情况 ====================

    @Test
    void shouldThrowOnIllegalCharacter() {
        assertThrows(LexerException.class, () -> scan("@"));
    }

    @Test
    void shouldThrowOnInvalidHexNumber() {
        assertThrows(LexerException.class, () -> scan("0x"));
    }

    @Test
    void shouldThrowOnInvalidScientificNotation() {
        assertThrows(LexerException.class, () -> scan("1e"));
    }

    // ==================== 综合场景 ====================

    @Test
    void shouldScanCompleteStatement() {
        List<Token> tokens = scan("var x = 1 + 2;");
        // var x = 1 + 2 ; = 7 个 Token
        assertEquals(7, tokens.size());
        assertEquals(TokenType.VAR, tokens.get(0).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
        assertEquals(TokenType.EQUAL, tokens.get(2).type());
        assertEquals(TokenType.NUMBER, tokens.get(3).type());
        assertEquals(TokenType.PLUS, tokens.get(4).type());
        assertEquals(TokenType.NUMBER, tokens.get(5).type());
        assertEquals(TokenType.SEMICOLON, tokens.get(6).type());
    }

    @Test
    void shouldScanFunctionDeclaration() {
        List<Token> tokens = scan("function add(a, b) { return a + b; }");
        assertEquals(TokenType.FUNCTION, tokens.get(0).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
        assertEquals("add", tokens.get(1).lexeme());
        assertEquals(TokenType.LEFT_PAREN, tokens.get(2).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(3).type());
        assertEquals(TokenType.COMMA, tokens.get(4).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(5).type());
        assertEquals(TokenType.RIGHT_PAREN, tokens.get(6).type());
    }

    @Test
    void shouldScanArrowFunction() {
        List<Token> tokens = scan("(x) => x + 1");
        assertEquals(TokenType.LEFT_PAREN, tokens.get(0).type());
        assertEquals(TokenType.IDENTIFIER, tokens.get(1).type());
        assertEquals(TokenType.RIGHT_PAREN, tokens.get(2).type());
        assertEquals(TokenType.ARROW, tokens.get(3).type());
    }

    @Test
    void shouldScanEqualVsArrow() {
        // 确保 = 和 => 正确区分
        List<Token> tokens = scan("x = y => z == w");
        assertEquals(TokenType.IDENTIFIER, tokens.get(0).type()); // x
        assertEquals(TokenType.EQUAL, tokens.get(1).type());       // =
        assertEquals(TokenType.IDENTIFIER, tokens.get(2).type()); // y
        assertEquals(TokenType.ARROW, tokens.get(3).type());       // =>
        assertEquals(TokenType.IDENTIFIER, tokens.get(4).type()); // z
        assertEquals(TokenType.EQUAL_EQUAL, tokens.get(5).type()); // ==
        assertEquals(TokenType.IDENTIFIER, tokens.get(6).type()); // w
    }

    @Test
    void shouldScanNullEscapeInString() {
        List<Token> tokens = scan("\"null\\0char\"");
        assertEquals("null\0char", tokens.get(0).literal());
    }
}
