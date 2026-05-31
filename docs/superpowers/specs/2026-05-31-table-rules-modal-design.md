# 表规则编辑 Modal 设计文档

## 背景

在 [VisualEditor.tsx](../../ds-web-app/src/pages/scene/tabs/VisualEditor.tsx) 中，每张表右侧有一个 ActionIcon（箭头图标），当前为静态展示，无交互功能。用户需要点击该图标后弹出 Modal，通过代码编辑器编辑该表对应的 `rules` 规则。

## 目标

为 VisualEditor 中的每张表添加 rules 编辑能力：
1. 点击表行右侧 ActionIcon → 弹出居中 Modal
2. Modal 内使用 Monaco Editor 以 YAML 格式编辑 rules
3. 底部显示规则格式提示和可用规则列表
4. 保存后更新 `runtimeConf`，关闭 Modal

## 非目标

- 不修改 structure / data Chip 的现有切换逻辑
- 不提供表单式规则编辑
- 不提供侧边规则参考面板

## 数据模型

### 现有类型定义

```typescript
// YamlListItem<T> = string | Record<string, T>
// TableItem = string | Record<string, { rules?: YamlListItem<any>[] }>
// Action = TableItem[]

interface SceneConfiguration {
    generate?: Generate
    data?: Action        // 数据同步表列表
    structure?: Action   // 结构同步表列表
    conf?: Action
}
```

### YAML 中的 Rules 格式示例

```yaml
data:
  - user_table                          # 纯字符串，无规则
  - order_table:                        # 对象格式，带规则
      rules:
        - filter: "status = 1"
        - primaryKeys: "id, tenant_id"
```

### 后端支持的规则类型

| 规则名 | 示例 |
|--------|------|
| filter | `filter: "status = 1"` |
| ignore | `ignore: "created_at"` |
| pass | `pass: "column_name"` |
| primaryKeys | `primaryKeys: "id, tenant_id"` |
| relation | `relation: "user_id -> user(id)"` |
| group | `group: "category"` |
| generate | `generate: "template_name"` |

规则格式支持两种写法：
- 字符串：`filter(status = 1)` 或 `@filter(status = 1)`
- 键值对：`filter: "status = 1"`

## 架构设计

### 数据流

```
用户点击 ActionIcon
    │
    ▼
VisualEditor 提取当前表的 rules
    │
    ▼
showModal 打开 TableRulesModal
    │
    ▼
Monaco Editor 显示 YAML 格式 rules
    │
    ▼
用户编辑 → 点击保存
    │
    ▼
YAML 解析为 JS 数组
    │
    ▼
更新 runtimeConf（data + structure 中的对应项）
    │
    ▼
关闭 Modal
```

### 规则提取逻辑

遍历 `runtimeConf.data` → `runtimeConf.structure`，找到首个匹配表名的对象格式项，提取其 `rules` 数组。如果找不到，返回空数组。

### 规则保存逻辑

1. 解析编辑器内容为 JS 数组
2. 如果数组为空 → 将该表项恢复为纯字符串格式
3. 如果数组有内容 → 替换为对象格式 `{ [tableName]: { rules: [...] } }`
4. 同时更新 `data` 和 `structure` 中该表的所有出现位置

## UI 设计

### Modal 规格

- 宽度：`600px`，居中显示
- 使用项目现有 `showModal` 工具封装
- 关闭方式：关闭按钮 / 点击遮罩 / Esc 键

### 内部布局（从上到下）

```
┌─────────────────────────────────────────────┐
│  ✕  编辑规则: {tableName}                    │
├─────────────────────────────────────────────┤
│                                             │
│  ┌───────────────────────────────────────┐  │
│  │ - filter: "status = 1"                │  │
│  │ - primaryKeys: "id, tenant_id"        │  │
│  │                                       │  │
│  │  (Monaco Editor, YAML 模式, 350px)    │  │
│  │                                       │  │
│  └───────────────────────────────────────┘  │
│                                             │
│  ┌───────────────────────────────────────┐  │
│  │ 💡 格式: ruleName(参数) 或 {ruleName:  │  │
│  │    参数}  可用: filter, primaryKeys,   │  │
│  │    ignore, pass, relation, group,      │  │
│  │    generate                            │  │
│  └───────────────────────────────────────┘  │
│                                             │
│         [  取消  ]      [  保存  ]           │
└─────────────────────────────────────────────┘
```

### 编辑器配置

| 属性 | 值 |
|------|-----|
| 语言 | `yaml` |
| 主题 | 跟随系统 dark/light（`$theme` atom） |
| 高度 | `350px` |
| 字号 | `13px` |
| minimap | 禁用 |
| 行号 | 显示 |
| readOnly | `false` |

### 底部提示条

- 背景色跟随主题：`gray.1`（light）/ `dark.6`（dark）
- 字号：`xs`
- 内容：规则格式说明 + 可用规则类型列表

### 保存按钮行为

- **解析成功**：更新 `runtimeConf`，关闭 Modal
- **解析失败**（YAML 语法错误）：在按钮旁显示错误提示，Modal 保持打开
- **取消**：关闭 Modal，不做任何修改

## 文件结构

### 修改文件

- `ds-web-app/src/pages/scene/tabs/VisualEditor.tsx`
  - 给 `TableItem` 组件的 ActionIcon 添加 `onClick` 事件处理器
  - 调用 `showModal` 打开 `TableRulesModal`

### 新建文件

- `ds-web-app/src/pages/scene/tabs/TableRulesModal.tsx`
  - 独立的 Modal 内容组件
  - 负责 Monaco Editor 渲染、YAML 解析/序列化、保存逻辑

### 复用文件（无需修改）

- `ds-web-app/src/utils/showModal.ts` — Modal 封装工具
- `ds-web-app/src/utils/scene/configuration-def.ts` — 类型定义
- `ds-web-app/src/store/scene.tsx` — Jotai atoms

## 依赖

| 依赖 | 用途 | 状态 |
|------|------|------|
| `js-yaml` | YAML 解析与序列化 | 需确认是否已安装 |
| `@monaco-editor/react` | Monaco Editor | 已安装 |
| `@mantine/core` | UI 组件 | 已安装 |
| `@mantine/modals` | Modal 系统 | 已安装 |

## 边界情况处理

| 场景 | 处理方案 |
|------|---------|
| 表无 rules | Modal 打开时编辑器显示为空或注释示例 |
| 编辑后清空所有 rules | 保存时将该表项恢复为纯字符串格式 |
| YAML 解析失败 | 保存按钮旁显示错误提示，不关闭 Modal |
| 表同时存在于 data 和 structure | 两者中的对应项同步更新 |
| 用户直接关闭 Modal（不保存） | 不做任何修改 |

## 测试计划

- [ ] 点击 ActionIcon 正确打开 Modal
- [ ] Modal 标题显示正确的表名
- [ ] 有 rules 的表正确加载 YAML 内容
- [ ] 无 rules 的表显示空编辑器
- [ ] 编辑后保存，runtimeConf 正确更新
- [ ] 清空 rules 后保存，表项恢复为字符串格式
- [ ] YAML 语法错误时正确提示，不关闭 Modal
- [ ] 取消/关闭 Modal 不修改数据
- [ ] dark/light 主题切换时编辑器主题同步
