package com.lio.lexer;

/**
 * 词法分析阶段的异常，携带源码位置信息
 */
public class LexerException extends RuntimeException {

    private final int line;
    private final int column;

    public LexerException(String message, int line, int column) {
        super("[%d:%d] %s".formatted(line, column, message));
        this.line = line;
        this.column = column;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }
}
