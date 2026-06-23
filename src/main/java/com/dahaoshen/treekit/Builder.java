package com.dahaoshen.treekit;

import java.io.Serializable;

/**
 * 建造者（替换 Hutool Builder）。
 *
 * @param <T> 构建结果类型
 * @author zhaowenhao
 * @since 2026-06-23
 */
@FunctionalInterface
public interface Builder<T> extends Serializable {

    /**
     * 构建目标对象。
     *
     * @return 构建结果
     */
    T build();
}
