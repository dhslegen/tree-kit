package com.dahaoshen.treekit.internal;

/**
 * 断言工具（替换 Hutool Assert）。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class Assert {

    private Assert() {
    }

    /**
     * 断言表达式为 false，否则抛出 {@link IllegalArgumentException}。
     *
     * @param expression 布尔表达式
     * @param message    断言失败的异常消息
     */
    public static void isFalse(boolean expression, String message) {
        if (expression) {
            throw new IllegalArgumentException(message);
        }
    }
}
