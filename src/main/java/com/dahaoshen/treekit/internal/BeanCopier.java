package com.dahaoshen.treekit.internal;

import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 反射属性拷贝，替换 Spring {@code BeanUtils.copyProperties(src, target, ignore...)}。
 * 以 target 可写属性为基准，从 source 找同名可读属性，类型兼容则拷贝；跳过 ignore 列表。
 *
 * <p><b>移植自</b> Spring {@code org.springframework.beans.BeanUtils#copyProperties} /
 * {@code #isAssignable} 与 {@code ReflectionUtils#makeAccessible} / {@code ClassUtils#isAssignable}，
 * 去除 Spring 依赖后改造：
 * <ul>
 *   <li>属性解析委托给移植版 {@link CachedIntrospectionResults}，<b>每个类只 introspect 一次</b>
 *       并缓存——这是相对朴素反射的核心性能优化。</li>
 *   <li>类型兼容判断去掉 {@code GenericTypeAwarePropertyDescriptor}：非泛型 setter 走原始可赋值
 *       快路径，泛型类型相等直接通过，其余回退原始类型可赋值判断（等价 Spring 对不可解析泛型的回退分支）。</li>
 *   <li>{@code source}/{@code target} 为 {@code null} 时<b>静默返回</b>（区别于 Spring 抛断言），
 *       沿用本库既有契约。</li>
 * </ul>
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
public final class BeanCopier {

    /** 包装类型 -> 原始类型 */
    private static final Map<Class<?>, Class<?>> WRAPPER_TO_PRIMITIVE = new IdentityHashMap<>(9);

    /** 原始类型 -> 包装类型 */
    private static final Map<Class<?>, Class<?>> PRIMITIVE_TO_WRAPPER = new IdentityHashMap<>(9);

    static {
        WRAPPER_TO_PRIMITIVE.put(Boolean.class, boolean.class);
        WRAPPER_TO_PRIMITIVE.put(Byte.class, byte.class);
        WRAPPER_TO_PRIMITIVE.put(Character.class, char.class);
        WRAPPER_TO_PRIMITIVE.put(Double.class, double.class);
        WRAPPER_TO_PRIMITIVE.put(Float.class, float.class);
        WRAPPER_TO_PRIMITIVE.put(Integer.class, int.class);
        WRAPPER_TO_PRIMITIVE.put(Long.class, long.class);
        WRAPPER_TO_PRIMITIVE.put(Short.class, short.class);
        WRAPPER_TO_PRIMITIVE.put(Void.class, void.class);
        for (Map.Entry<Class<?>, Class<?>> entry : WRAPPER_TO_PRIMITIVE.entrySet()) {
            PRIMITIVE_TO_WRAPPER.put(entry.getValue(), entry.getKey());
        }
    }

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
        // 本库契约：源或目标为 null 时静默返回（Spring 此处抛断言）
        if (source == null || target == null) {
            return;
        }
        Set<String> ignoredProps = (ignoreProperties != null && ignoreProperties.length > 0)
                ? new HashSet<>(Arrays.asList(ignoreProperties)) : null;

        Class<?> actualEditable = target.getClass();
        PropertyDescriptor[] targetPds = CachedIntrospectionResults.forClass(actualEditable)
                .getPropertyDescriptors();
        // 源与目标同类时，targetPd 即可作 sourcePd，省去一次查找（Spring 同款优化）
        CachedIntrospectionResults sourceResults = (actualEditable != source.getClass())
                ? CachedIntrospectionResults.forClass(source.getClass()) : null;

        for (PropertyDescriptor targetPd : targetPds) {
            Method writeMethod = targetPd.getWriteMethod();
            if (writeMethod == null || (ignoredProps != null && ignoredProps.contains(targetPd.getName()))) {
                continue;
            }
            PropertyDescriptor sourcePd = (sourceResults != null)
                    ? sourceResults.getPropertyDescriptor(targetPd.getName()) : targetPd;
            if (sourcePd == null) {
                continue;
            }
            Method readMethod = sourcePd.getReadMethod();
            if (readMethod == null || !isAssignable(writeMethod, readMethod)) {
                continue;
            }
            try {
                makeAccessible(readMethod);
                Object value = readMethod.invoke(source);
                makeAccessible(writeMethod);
                writeMethod.invoke(target, value);
            } catch (Throwable ex) {
                throw new IllegalStateException(
                        "无法拷贝属性 '" + targetPd.getName() + "' 从 source 到 target", ex);
            }
        }
    }

    /**
     * 判断 source 读方法返回类型能否赋给 target 写方法入参类型。
     * 移植自 Spring {@code BeanUtils#isAssignable}，去 {@code GenericTypeAwarePropertyDescriptor} 依赖。
     *
     * @param writeMethod target 写方法
     * @param readMethod  source 读方法
     * @return 是否类型兼容
     */
    private static boolean isAssignable(Method writeMethod, Method readMethod) {
        Type paramType = writeMethod.getGenericParameterTypes()[0];
        if (paramType instanceof Class) {
            return isAssignable((Class<?>) paramType, readMethod.getReturnType());
        }
        if (paramType.equals(readMethod.getGenericReturnType())) {
            return true;
        }
        // 泛型不可解析时回退原始类型判断（等价 Spring 的 ClassUtils.isAssignable 回退分支）
        return isAssignable(writeMethod.getParameterTypes()[0], readMethod.getReturnType());
    }

    /**
     * 原始类型可赋值判断，考虑原始类型与包装类型的装箱兼容。
     * 移植自 Spring {@code ClassUtils#isAssignable}。
     *
     * @param lhsType 目标（左值）类型
     * @param rhsType 源（右值）类型
     * @return rhsType 是否可赋给 lhsType
     */
    private static boolean isAssignable(Class<?> lhsType, Class<?> rhsType) {
        if (lhsType.isAssignableFrom(rhsType)) {
            return true;
        }
        if (lhsType.isPrimitive()) {
            return lhsType == WRAPPER_TO_PRIMITIVE.get(rhsType);
        } else if (rhsType.isPrimitive()) {
            Class<?> resolvedWrapper = PRIMITIVE_TO_WRAPPER.get(rhsType);
            return (resolvedWrapper != null && lhsType.isAssignableFrom(resolvedWrapper));
        }
        return false;
    }

    /**
     * 仅当方法不可公开访问时才放开访问检查。移植自 Spring {@code ReflectionUtils#makeAccessible}。
     *
     * @param method 反射方法
     */
    @SuppressWarnings("deprecation")
    private static void makeAccessible(Method method) {
        if ((!Modifier.isPublic(method.getModifiers())
                || !Modifier.isPublic(method.getDeclaringClass().getModifiers()))
                && !method.isAccessible()) {
            method.setAccessible(true);
        }
    }
}
