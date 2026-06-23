package com.dahaoshen.treekit.internal;

import lombok.Data;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BeanCopierTest {

    @Data
    static class Bean {
        private Long id;
        private String name;
        private String secret;
    }

    @Test
    void 拷贝同名属性并跳过忽略字段() {
        Bean src = new Bean();
        src.setId(1L);
        src.setName("n");
        src.setSecret("s");
        Bean dst = new Bean();
        BeanCopier.copy(src, dst, "secret");
        assertThat(dst.getId()).isEqualTo(1L);
        assertThat(dst.getName()).isEqualTo("n");
        assertThat(dst.getSecret()).isNull();
    }

    @Test
    void 源或目标为null安全返回() {
        BeanCopier.copy(null, new Bean());
        BeanCopier.copy(new Bean(), null);
    }

    @Data
    static class Source {
        private Long id;
        private String name;
        private String extra;
    }

    @Data
    static class Target {
        private Long id;
        private String name;
        private Integer onlyInTarget;
    }

    @Test
    void 跨不同类按同名属性拷贝交集字段() {
        Source src = new Source();
        src.setId(9L);
        src.setName("cross");
        src.setExtra("ignored-by-absence");
        Target dst = new Target();
        // 不同类：走 sourceResults 按名查找分支；交集 id/name 拷贝，
        // src 独有 extra、dst 独有 onlyInTarget 各自不受影响
        BeanCopier.copy(src, dst);
        assertThat(dst.getId()).isEqualTo(9L);
        assertThat(dst.getName()).isEqualTo("cross");
        assertThat(dst.getOnlyInTarget()).isNull();
    }
}
