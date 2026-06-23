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
}
