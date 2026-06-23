package com.dahaoshen.treekit.internal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StrKitTest {

    @Test
    void format替换占位符() {
        assertThat(StrKit.format("{}{}[{}]", "  ", "name", 7)).isEqualTo("  name[7]");
    }

    @Test
    void repeat重复字符() {
        assertThat(StrKit.repeat(' ', 3)).isEqualTo("   ");
        assertThat(StrKit.repeat(' ', 0)).isEmpty();
    }
}
