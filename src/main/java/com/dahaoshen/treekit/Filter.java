package com.dahaoshen.treekit;

/**
 * 过滤规则（替换 Hutool Filter）。
 *
 * @param <T> 被检对象类型
 * @author zhaowenhao
 * @since 2026-06-23
 */
@FunctionalInterface
public interface Filter<T> {

    /**
     * 是否保留该对象。
     *
     * @param t 被检对象
     * @return 满足条件返回 true（保留）
     */
    boolean accept(T t);
}
