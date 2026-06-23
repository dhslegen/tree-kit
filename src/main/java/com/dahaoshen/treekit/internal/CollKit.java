package com.dahaoshen.treekit.internal;

import java.util.Collection;

/**
 * 集合判空工具（替换 Hutool CollUtil / Spring CollectionUtils）。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class CollKit {

    private CollKit() {
    }

    public static boolean isEmpty(Collection<?> c) {
        return c == null || c.isEmpty();
    }

    public static boolean isNotEmpty(Collection<?> c) {
        return !isEmpty(c);
    }
}
