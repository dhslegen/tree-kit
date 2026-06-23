package com.dahaoshen.treekit.internal;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 反射属性拷贝，替换 Spring BeanUtils.copyProperties(src, target, ignore...)。
 * 以 target 可写属性为基准，从 source 找同名可读属性，类型兼容则拷贝；跳过 ignore 列表。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class BeanCopier {

    private BeanCopier() {
    }

    /**
     * 把 source 的同名属性拷贝到 target，跳过 ignoreProperties。
     *
     * @param source           源对象
     * @param target           目标对象
     * @param ignoreProperties 忽略的属性名
     */
    public static void copy(Object source, Object target, String... ignoreProperties) {
        if (source == null || target == null) {
            return;
        }
        Set<String> ignore = ignoreProperties == null ? Collections.emptySet()
                : new HashSet<>(Arrays.asList(ignoreProperties));
        try {
            PropertyDescriptor[] targetPds = Introspector
                    .getBeanInfo(target.getClass(), Object.class).getPropertyDescriptors();
            for (PropertyDescriptor targetPd : targetPds) {
                Method writeMethod = targetPd.getWriteMethod();
                if (writeMethod == null || ignore.contains(targetPd.getName())) {
                    continue;
                }
                PropertyDescriptor sourcePd = findPd(source.getClass(), targetPd.getName());
                if (sourcePd == null) {
                    continue;
                }
                Method readMethod = sourcePd.getReadMethod();
                if (readMethod == null) {
                    continue;
                }
                if (!writeMethod.getParameterTypes()[0].isAssignableFrom(readMethod.getReturnType())) {
                    continue;
                }
                readMethod.setAccessible(true);
                writeMethod.setAccessible(true);
                writeMethod.invoke(target, readMethod.invoke(source));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Bean 属性拷贝失败: " + e.getMessage(), e);
        }
    }

    private static PropertyDescriptor findPd(Class<?> clazz, String name) {
        try {
            for (PropertyDescriptor pd : Introspector
                    .getBeanInfo(clazz, Object.class).getPropertyDescriptors()) {
                if (pd.getName().equals(name)) {
                    return pd;
                }
            }
        } catch (IntrospectionException ignored) {
            // 无法 introspect 时返回 null
        }
        return null;
    }
}
