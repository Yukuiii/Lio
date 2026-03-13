package com.lio.parser;

import com.lio.token.Token;

/**
 * 语法分析阶段的异常，携带出错 Token 的位置信息
 */
public class ParserException extends RuntimeException {

    private final Token token;

    public ParserException(String message, Token token) {
        super("[%d:%d] %s".formatted(token.line(), token.column(), message));
        this.token = token;
    }

    public Token getToken() {
        return token;
    }
}
