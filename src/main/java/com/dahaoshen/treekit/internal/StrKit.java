package com.dahaoshen.treekit.internal;

import java.util.Arrays;

/**
 * 字符串工具（替换 Hutool CharSequenceUtil.format / repeat + CharPool）。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class StrKit {

    private StrKit() {
    }

    /**
     * {} 占位符格式化（同 rest-core MessageFormatter 逻辑）。
     *
     * @param pattern 含 {} 占位符的模板，可为 null
     * @param args    填充参数
     * @return 格式化结果
     */
    public static String format(String pattern, Object... args) {
        if (pattern == null) {
            return null;
        }
        if (args == null || args.length == 0) {
            return pattern;
        }
        StringBuilder sb = new StringBuilder(pattern.length() + 48);
        int argIndex = 0;
        int i = 0;
        while (i < pattern.length()) {
            int j = pattern.indexOf("{}", i);
            if (j == -1 || argIndex >= args.length) {
                sb.append(pattern, i, pattern.length());
                return sb.toString();
            }
            sb.append(pattern, i, j);
            sb.append(args[argIndex] == null ? "null" : String.valueOf(args[argIndex]));
            argIndex++;
            i = j + 2;
        }
        return sb.toString();
    }

    /**
     * 重复字符 count 次（Java 8 兼容，不依赖 String.repeat）。
     *
     * @param c     字符
     * @param count 次数
     * @return 重复结果，count &lt;= 0 时返回空串
     */
    public static String repeat(char c, int count) {
        if (count <= 0) {
            return "";
        }
        char[] arr = new char[count];
        Arrays.fill(arr, c);
        return new String(arr);
    }
}
