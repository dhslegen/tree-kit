package com.dahaoshen.treekit.internal;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MapKitTest {

    @Test
    void 按value升序() {
        Map<String, Integer> m = new HashMap<>();
        m.put("a", 3);
        m.put("b", 1);
        m.put("c", 2);
        assertThat(MapKit.sortByValue(m, false).keySet()).containsExactly("b", "c", "a");
    }

    @Test
    void isEmpty判空() {
        assertThat(MapKit.isEmpty(null)).isTrue();
        assertThat(MapKit.isEmpty(new HashMap<>())).isTrue();
    }
}
