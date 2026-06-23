package com.dahaoshen.treekit;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TreeUtilTest {

    @Data
    @EqualsAndHashCode(callSuper = false)
    static class MenuNode extends AbstractTreeNode<Long, MenuNode> {
        private Long id;
        private Long parentId;
        private String name;
        private Integer weight;

        @Override
        public Comparable<?> getWeight() {
            return weight;
        }

        @Override
        public MenuNode createEmpty() {
            return new MenuNode();
        }
    }

    private MenuNode node(long id, Long parentId, String name, int weight) {
        MenuNode n = new MenuNode();
        n.setId(id);
        n.setParentId(parentId);
        n.setName(name);
        n.setWeight(weight);
        return n;
    }

    @Test
    void 构建树并校验父子与weight升序() {
        List<MenuNode> flat = Arrays.asList(
                node(1, 0L, "root", 1),
                node(2, 1L, "child-b", 2),
                node(3, 1L, "child-a", 1)
        );
        // build 返回根(id=0 空根)的子节点列表
        List<MenuNode> roots = TreeUtil.build(flat, 0L);
        assertThat(roots).hasSize(1);

        MenuNode root = roots.get(0);
        assertThat(root.getName()).isEqualTo("root");
        assertThat(root.getChildren()).hasSize(2);
        // weight 升序：child-a(1) 在 child-b(2) 前
        assertThat(root.getChildren()).extracting(MenuNode::getName)
                .containsExactly("child-a", "child-b");
    }

    @Test
    void filterNew克隆后过滤保留匹配节点及父链() {
        List<MenuNode> flat = Arrays.asList(
                node(1, 0L, "root", 1),
                node(2, 1L, "keep", 2),
                node(3, 1L, "drop", 1)
        );
        MenuNode emptyRoot = TreeUtil.buildSingle(flat, 0L);
        MenuNode realRoot = emptyRoot.getChildren().get(0);

        // filterNew 走 cloneTree（BeanCopier 拷贝）→ filter：保留 keep 及其父 root
        MenuNode filtered = TreeUtil.filterNew(realRoot, n -> "keep".equals(n.getName()));
        assertThat(filtered).isNotNull();
        assertThat(filtered.getName()).isEqualTo("root");
        assertThat(filtered.getChildren()).extracting(MenuNode::getName).containsExactly("keep");

        // 原树未被修改（filterNew 克隆）：仍含 keep 与 drop
        assertThat(realRoot.getChildren()).extracting(MenuNode::getName)
                .containsExactlyInAnyOrder("keep", "drop");
    }

    @Test
    void getParentNames返回父链名称() {
        List<MenuNode> flat = Arrays.asList(
                node(1, 0L, "root", 1),
                node(2, 1L, "mid", 1),
                node(3, 2L, "leaf", 1)
        );
        // rootId=1L：id=1 为真实有名根（避免虚拟空根 name=null 混入父链）
        MenuNode root = TreeUtil.buildSingle(flat, 1L);
        MenuNode leaf = root.getNode(3L);
        assertThat(leaf).isNotNull();
        assertThat(TreeUtil.getParentNames(leaf, false))
                .containsExactly("mid", "root");
    }
}
