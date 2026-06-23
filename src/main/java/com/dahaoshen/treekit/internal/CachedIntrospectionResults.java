package com.dahaoshen.treekit.internal;

import java.beans.BeanInfo;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.SoftReference;
import java.security.ProtectionDomain;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 缓存某个 Java 类的 JavaBeans {@link PropertyDescriptor} 信息，避免每次属性拷贝都重复执行
 * 高昂的 {@link Introspector#getBeanInfo} 解析。
 *
 * <p><b>移植自</b> Spring {@code org.springframework.beans.CachedIntrospectionResults}
 * 与 {@code org.springframework.util.ClassUtils#isCacheSafe}，去除对 Spring 的依赖后改造：
 * <ul>
 *   <li>BeanInfo 获取改用 JDK {@link Introspector#getBeanInfo(Class, Class)}（stopClass=Object）；
 *       解析后调用 {@link Introspector#flushFromCaches} 清掉 JDK 全局软缓存，避免其长期 pin 住
 *       类与类加载器（Spring 通过自有 BeanInfoFactory 绕开 {@code java.beans.Introspector} 达到同样目的）。</li>
 *   <li>非 cache-safe 类的软引用缓存以「带 key 的 {@link SoftReference} 子类 + {@link ReferenceQueue}」
 *       复刻，替代 Spring 的 {@code ConcurrentReferenceHashMap}。</li>
 * </ul>
 *
 * <p>缓存策略与 Spring 一致：bean 类对本类<b>缓存安全</b>（同一或祖先类加载器，如 fat-jar 单类加载器）
 * 则强引用缓存；否则软引用缓存，GC 可在内存压力下回收，避免共享容器 / 热部署场景的类加载器泄漏。
 * 非应用代码直接使用。
 *
 * @author zhaowenhao
 * @since 2026-06-23
 */
final class CachedIntrospectionResults {

    /**
     * 以 Class 为键、强引用持有 CachedIntrospectionResults 的缓存，用于缓存安全的 bean 类。
     */
    static final ConcurrentMap<Class<?>, CachedIntrospectionResults> strongClassCache =
            new ConcurrentHashMap<>(64);

    /**
     * 以 Class 为键、软引用持有 CachedIntrospectionResults 的缓存，用于非缓存安全的 bean 类。
     */
    static final ConcurrentMap<Class<?>, SoftValue> softClassCache = new ConcurrentHashMap<>(64);

    /**
     * 本类「始终接受」其类的类加载器集合，即便这些类按规则不属于缓存安全。
     */
    static final Set<ClassLoader> acceptedClassLoaders = ConcurrentHashMap.newKeySet(16);

    /** 已被 GC 清除的软引用入队于此，用于惰性剔除失效缓存项。 */
    private static final ReferenceQueue<CachedIntrospectionResults> softQueue = new ReferenceQueue<>();

    /** 按属性名索引的 PropertyDescriptor（LinkedHashMap 保持声明顺序）。 */
    private final Map<String, PropertyDescriptor> propertyDescriptors;

    /**
     * 为给定 bean 类创建实例，解析并缓存其 PropertyDescriptor。
     *
     * @param beanClass 待解析的 bean 类
     */
    private CachedIntrospectionResults(Class<?> beanClass) {
        try {
            BeanInfo beanInfo = Introspector.getBeanInfo(beanClass, Object.class);
            this.propertyDescriptors = new LinkedHashMap<>();
            // 此调用较慢，故只做一次
            for (PropertyDescriptor pd : beanInfo.getPropertyDescriptors()) {
                if (pd.getWriteMethod() == null
                        && isInvalidReadOnlyPropertyType(pd.getPropertyType(), beanClass)) {
                    // 忽略 ClassLoader / ProtectionDomain 等只读属性，无需绑定
                    continue;
                }
                this.propertyDescriptors.put(pd.getName(), pd);
            }
            // 改造点：清掉 JDK Introspector 的全局软缓存，避免其长期 pin 住类与类加载器
            Introspector.flushFromCaches(beanClass);
        } catch (IntrospectionException ex) {
            throw new IllegalStateException("无法获取 BeanInfo: " + beanClass.getName(), ex);
        }
    }

    /**
     * 为给定 bean 类获取（必要时创建并缓存）CachedIntrospectionResults。
     *
     * @param beanClass 待解析的 bean 类
     * @return 对应的 CachedIntrospectionResults
     */
    static CachedIntrospectionResults forClass(Class<?> beanClass) {
        CachedIntrospectionResults results = strongClassCache.get(beanClass);
        if (results != null) {
            return results;
        }
        SoftValue ref = softClassCache.get(beanClass);
        if (ref != null) {
            results = ref.get();
            if (results != null) {
                return results;
            }
        }

        results = new CachedIntrospectionResults(beanClass);

        if (isCacheSafe(beanClass, CachedIntrospectionResults.class.getClassLoader())
                || isClassLoaderAccepted(beanClass.getClassLoader())) {
            CachedIntrospectionResults existing = strongClassCache.putIfAbsent(beanClass, results);
            return (existing != null ? existing : results);
        } else {
            pruneSoftCache();
            softClassCache.put(beanClass, new SoftValue(beanClass, results, softQueue));
            return results;
        }
    }

    /**
     * 把给定类加载器标记为缓存安全，即便其类按规则不属于缓存安全。
     * 仅当 Spring/本库 jar 位于与应用生命周期解耦的「公共」类加载器（如系统类加载器）时才需要；
     * 启动时的每次 {@code acceptClassLoader} 都应与关停时的 {@link #clearClassLoader} 配对。
     *
     * @param classLoader 要接受的类加载器
     */
    static void acceptClassLoader(ClassLoader classLoader) {
        if (classLoader != null) {
            acceptedClassLoaders.add(classLoader);
        }
    }

    /**
     * 清除给定类加载器（及其子加载器）下所有类的 introspection 缓存，并将其移出接受列表。
     * 热部署 / 类加载器重载场景下应主动调用以释放对旧类的引用。
     *
     * @param classLoader 要清缓存的类加载器
     */
    static void clearClassLoader(ClassLoader classLoader) {
        acceptedClassLoaders.removeIf(registered -> isUnderneathClassLoader(registered, classLoader));
        strongClassCache.keySet().removeIf(
                beanClass -> isUnderneathClassLoader(beanClass.getClassLoader(), classLoader));
        softClassCache.keySet().removeIf(
                beanClass -> isUnderneathClassLoader(beanClass.getClassLoader(), classLoader));
    }

    /**
     * 按属性名获取 PropertyDescriptor，带 Spring 同款大小写首字母宽松回退。
     *
     * @param name 属性名
     * @return 对应描述符，不存在返回 {@code null}
     */
    PropertyDescriptor getPropertyDescriptor(String name) {
        PropertyDescriptor pd = this.propertyDescriptors.get(name);
        if (pd == null && name != null && !name.isEmpty()) {
            // 与 Spring Property 一致的宽松回退
            pd = this.propertyDescriptors.get(uncapitalize(name));
            if (pd == null) {
                pd = this.propertyDescriptors.get(capitalize(name));
            }
        }
        return pd;
    }

    /**
     * 获取全部属性描述符。
     *
     * @return 属性描述符数组（保持声明顺序）
     */
    PropertyDescriptor[] getPropertyDescriptors() {
        return this.propertyDescriptors.values().toArray(new PropertyDescriptor[0]);
    }

    /**
     * 清空两级缓存（强 / 软）。仅热部署 / 测试场景需要。
     */
    static void clearCache() {
        strongClassCache.clear();
        softClassCache.clear();
    }

    /**
     * 检查本类是否已配置为接受给定类加载器。
     *
     * @param classLoader 待检查的类加载器
     * @return 是否被接受
     */
    private static boolean isClassLoaderAccepted(ClassLoader classLoader) {
        for (ClassLoader accepted : acceptedClassLoaders) {
            if (isUnderneathClassLoader(classLoader, accepted)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查 candidate 是否在 parent 的类加载器层级之下（即 parent 是否在 candidate 的祖先链中）。
     *
     * @param candidate 待检查的子类加载器
     * @param parent    父类加载器
     * @return candidate 是否处于 parent 之下
     */
    private static boolean isUnderneathClassLoader(ClassLoader candidate, ClassLoader parent) {
        if (candidate == parent) {
            return true;
        }
        if (candidate == null) {
            return false;
        }
        ClassLoader current = candidate;
        while (current != null) {
            current = current.getParent();
            if (current == parent) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断给定类对给定类加载器是否缓存安全：其类加载器为目标加载器本身、为 null（bootstrap），
     * 或为目标加载器的祖先时安全；为子加载器时不安全。
     * 移植自 Spring {@code ClassUtils#isCacheSafe}。
     *
     * @param clazz       待检查的类
     * @param classLoader 缓存所属的类加载器
     * @return 是否缓存安全
     */
    private static boolean isCacheSafe(Class<?> clazz, ClassLoader classLoader) {
        try {
            ClassLoader target = clazz.getClassLoader();
            // 常见情形
            if (target == classLoader || target == null) {
                return true;
            }
            if (classLoader == null) {
                return false;
            }
            // 在祖先中匹配 -> 安全
            ClassLoader current = classLoader;
            while (current != null) {
                current = current.getParent();
                if (current == target) {
                    return true;
                }
            }
            // 在子孙中匹配 -> 不安全
            while (target != null) {
                target = target.getParent();
                if (target == classLoader) {
                    return false;
                }
            }
        } catch (SecurityException ex) {
            // 落到下方可加载性检查
        }
        // 无父子关系的类加载器回退：同名类能从给定加载器加载到同一 Class 即安全
        return (classLoader != null && isLoadable(clazz, classLoader));
    }

    /**
     * 检查给定类能否被给定类加载器加载为同一个 Class。
     *
     * @param clazz       待检查的类
     * @param classLoader 目标类加载器
     * @return 是否可加载为同一 Class
     */
    private static boolean isLoadable(Class<?> clazz, ClassLoader classLoader) {
        try {
            return (clazz == classLoader.loadClass(clazz.getName()));
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }

    /**
     * 是否为应忽略的只读属性类型（ClassLoader / ProtectionDomain / 非自身的 AutoCloseable）。
     * 移植自 Spring CachedIntrospectionResults 同名方法。
     *
     * @param returnType 属性类型
     * @param beanClass  bean 类
     * @return 是否为无效只读类型
     */
    private static boolean isInvalidReadOnlyPropertyType(Class<?> returnType, Class<?> beanClass) {
        return (returnType != null && (ClassLoader.class.isAssignableFrom(returnType)
                || ProtectionDomain.class.isAssignableFrom(returnType)
                || (AutoCloseable.class.isAssignableFrom(returnType)
                && !AutoCloseable.class.isAssignableFrom(beanClass))));
    }

    private static String capitalize(String str) {
        if (str.isEmpty()) {
            return str;
        }
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }

    private static String uncapitalize(String str) {
        if (str.isEmpty()) {
            return str;
        }
        return Character.toLowerCase(str.charAt(0)) + str.substring(1);
    }

    /**
     * 惰性剔除：把已被 GC 清除、入队的软引用从软缓存中移除。
     */
    private static void pruneSoftCache() {
        Reference<? extends CachedIntrospectionResults> ref;
        while ((ref = softQueue.poll()) != null) {
            SoftValue sv = (SoftValue) ref;
            softClassCache.remove(sv.key, sv);
        }
    }

    /**
     * 携带 Class 键的软引用，便于失效后从软缓存定位并移除对应条目。
     */
    private static final class SoftValue extends SoftReference<CachedIntrospectionResults> {

        /** 该软引用对应的 bean 类键 */
        private final Class<?> key;

        SoftValue(Class<?> key, CachedIntrospectionResults value,
                  ReferenceQueue<CachedIntrospectionResults> queue) {
            super(value, queue);
            this.key = key;
        }
    }
}
