package com.dahaoshen.treekit.internal;

/**
 * 对象比较工具（替换 Hutool CompareUtil.compare）。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class ObjKit {

    private ObjKit() {
    }

    /**
     * null-safe Comparable 比较：null 视为最小（对齐 Hutool CompareUtil.compare）。
     *
     * @param a 比较对象 a
     * @param b 比较对象 b
     * @return a 小于/等于/大于 b 时分别返回负/零/正
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static int compare(Comparable a, Comparable b) {
        if (a == b) {
            return 0;
        }
        if (a == null) {
            return -1;
        }
        if (b == null) {
            return 1;
        }
        return a.compareTo(b);
    }
}
