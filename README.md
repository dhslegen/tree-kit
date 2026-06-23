# tree-kit

通用树形结构工具：`TreeNode`/`TreeBuilder`/`TreeUtil`——把扁平节点列表构建为树、过滤、克隆、打印。

**零 Spring、零 Hutool 运行时依赖**（内建等价工具）。仅依赖 Lombok（编译期）与 Jackson（optional，仅 `@JsonIgnore`）。
包名稳定为 `com.dahaoshen.treekit`，供任意项目与代码生成器复用。

## 引入

```xml
<dependency>
    <groupId>com.dahaoshen</groupId>
    <artifactId>tree-kit</artifactId>
    <version>1.0.0</version>
</dependency>
```

## 用法

定义节点（继承 `AbstractTreeNode`，提供 `id`/`parentId`/`name`/`weight`）：

```java
@Data
@EqualsAndHashCode(callSuper = false)
public class MenuNode extends AbstractTreeNode<Long, MenuNode> {
    private Long id;
    private Long parentId;
    private String name;
    private Integer weight;
    @Override public Comparable<?> getWeight() { return weight; }
}
```

构建树：

```java
List<MenuNode> flat = ...;            // 扁平列表
MenuNode root = TreeUtil.build(flat, 0L);   // rootId = 0
// 子节点按 weight 升序；支持 filter / clone / 打印
```

## License

Apache-2.0
