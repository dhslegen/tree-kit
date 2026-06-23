package com.dahaoshen.treekit.internal;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Map 工具（替换 Hutool MapUtil.isEmpty / sortByValue）。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class MapKit {

    private MapKit() {
    }

    public static boolean isEmpty(Map<?, ?> m) {
        return m == null || m.isEmpty();
    }

    /**
     * 按 value 排序（对齐 Hutool MapUtil.sortByValue）：isDesc=false 升序，返回 LinkedHashMap。
     *
     * @param map    待排序 Map（value 须实现 Comparable）
     * @param isDesc 是否降序
     * @param <K>    键类型
     * @param <V>    值类型（Comparable）
     * @return 按 value 排序后的 LinkedHashMap
     */
    public static <K, V extends Comparable<? super V>> Map<K, V> sortByValue(Map<K, V> map, boolean isDesc) {
        Map<K, V> result = new LinkedHashMap<>();
        if (isEmpty(map)) {
            return result;
        }
        Comparator<Map.Entry<K, V>> cmp = Comparator.comparing(Map.Entry::getValue);
        if (isDesc) {
            cmp = cmp.reversed();
        }
        map.entrySet().stream().sorted(cmp).forEachOrdered(e -> result.put(e.getKey(), e.getValue()));
        return result;
    }
}
