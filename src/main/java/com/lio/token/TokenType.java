package com.lio.token;

/**
 * 定义 Lio 解释器支持的所有 Token 类型
 */
public enum TokenType {

    // ========== 单字符分隔符/运算符 ==========
    LEFT_PAREN,     // (
    RIGHT_PAREN,    // )
    LEFT_BRACE,     // {
    RIGHT_BRACE,    // }
    LEFT_BRACKET,   // [
    RIGHT_BRACKET,  // ]
    COMMA,          // ,
    DOT,            // .
    SEMICOLON,      // ;
    COLON,          // :
    PLUS,           // +
    MINUS,          // -
    STAR,           // *
    SLASH,          // /
    PERCENT,        // %
    TILDE,          // ~
    QUESTION,       // ?

    // ========== 双字符运算符 ==========
    BANG,                   // !
    BANG_EQUAL,             // !=
    EQUAL,                  // =
    EQUAL_EQUAL,            // ==
    GREATER,                // >
    GREATER_EQUAL,          // >=
    LESS,                   // <
    LESS_EQUAL,             // <=
    PLUS_PLUS,              // ++
    MINUS_MINUS,            // --
    PLUS_EQUAL,             // +=
    MINUS_EQUAL,            // -=
    STAR_EQUAL,             // *=
    SLASH_EQUAL,            // /=
    PERCENT_EQUAL,          // %=
    AMPERSAND,              // &
    AMPERSAND_AMPERSAND,    // &&
    PIPE,                   // |
    PIPE_PIPE,              // ||
    ARROW,                  // =>
    LESS_LESS,              // <<
    GREATER_GREATER,        // >>
    CARET,                  // ^

    // ========== 三字符运算符 ==========
    GREATER_GREATER_GREATER,    // >>>
    DOT_DOT_DOT,               // ...

    // ========== 字面量 ==========
    IDENTIFIER,         // 标识符
    STRING,             // 字符串字面量
    NUMBER,             // 数字字面量
    TEMPLATE_STRING,    // 模板字符串（无插值纯文本）
    TEMPLATE_HEAD,      // 模板字符串头部 `text${  
    TEMPLATE_MIDDLE,    // 模板字符串中部 }text${  
    TEMPLATE_TAIL,      // 模板字符串尾部 }text`

    // ========== 关键字 - 变量声明 ==========
    VAR,        // var
    LET,        // let
    CONST,      // const

    // ========== 关键字 - 函数与控制流 ==========
    FUNCTION,   // function
    RETURN,     // return
    IF,         // if
    ELSE,       // else
    WHILE,      // while
    FOR,        // for
    DO,         // do
    BREAK,      // break
    CONTINUE,   // continue

    // ========== 关键字 - 面向对象 ==========
    CLASS,      // class
    EXTENDS,    // extends
    SUPER,      // super
    THIS,       // this
    NEW,        // new
    STATIC,     // static
    GET,        // get
    SET,        // set

    // ========== 关键字 - 值与类型 ==========
    NULL,           // null
    TRUE,           // true
    FALSE,          // false
    UNDEFINED,      // undefined
    TYPEOF,         // typeof
    INSTANCEOF,     // instanceof
    VOID,           // void
    DELETE,         // delete

    // ========== 关键字 - 迭代与集合 ==========
    IN,     // in
    OF,     // of

    // ========== 关键字 - 分支 ==========
    SWITCH,     // switch
    CASE,       // case
    DEFAULT,    // default

    // ========== 关键字 - 异常处理 ==========
    THROW,      // throw
    TRY,        // try
    CATCH,      // catch
    FINALLY,    // finally

    // ========== 关键字 - 模块 ==========
    IMPORT,     // import
    EXPORT,     // export
    FROM,       // from
    AS,         // as

    // ========== 关键字 - 异步 ==========
    ASYNC,      // async
    AWAIT,      // await
    YIELD,      // yield

    // ========== 特殊 Token ==========
    EOF,        // 文件结束标记
    NEWLINE     // 换行符
}
