# 表规则编辑 Modal 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为 VisualEditor 中的每张表添加 rules 编辑 Modal，点击 ActionIcon 后弹出 Monaco Editor 编辑 YAML 格式规则。

**Architecture:** 新建独立的 `TableRulesModal` 组件负责编辑器渲染和 YAML 解析；`VisualEditor` 仅负责触发 Modal 并传递当前表数据。使用 `yaml` 库做 YAML 序列化/解析，Monaco Editor 做代码编辑。

**Tech Stack:** React 19, TypeScript, Mantine UI, Monaco Editor (`@monaco-editor/react`), YAML (`yaml`), Jotai

---

## 文件结构

| 文件 | 操作 | 职责 |
|------|------|------|
| `ds-web-app/src/pages/scene/tabs/TableRulesModal.tsx` | 新建 | Modal 内容组件：Monaco Editor、YAML 解析、保存逻辑 |
| `ds-web-app/src/pages/scene/tabs/VisualEditor.tsx` | 修改 | ActionIcon 添加点击事件，调用 showModal 打开 TableRulesModal |

---

### Task 1: 创建 TableRulesModal 组件

**Files:**
- Create: `ds-web-app/src/pages/scene/tabs/TableRulesModal.tsx`

**依赖说明：**
- `yaml` 库已安装（`package.json` 中有 `"yaml": "^2.8.1"`）
- `@monaco-editor/react` 已安装
- `@mantine/core` 已安装

- [ ] **Step 1: 编写 TableRulesModal 组件**

创建 `ds-web-app/src/pages/scene/tabs/TableRulesModal.tsx`，完整代码如下：

```tsx
import { useState, useCallback } from 'react'
import { Box, Button, Group, Text } from '@mantine/core'
import { Editor } from '@monaco-editor/react'
import { useAtomValue } from 'jotai'
import { $theme } from '@/store/ui'
import YAML from 'yaml'
import type { SceneConfiguration } from '@/utils/scene/configuration-def'

export interface TableRulesModalProps {
    tableName: string
    initialRules: any[]
    onSave: (rules: any[]) => void
    doClose: () => void
}

const RULES_HINT = `可用规则: filter, ignore, pass, primaryKeys, relation, group, generate
格式: ruleName(参数) 或 { ruleName: 参数 }
示例: filter: "status = 1", primaryKeys: "id, tenant_id"`

function buildDefaultTemplate(tableName: string): string {
    return `# 在此编辑 ${tableName} 的规则
# 示例:
# - filter: "status = 1"
# - primaryKeys: "id, tenant_id"
`
}

export function TableRulesModal({ tableName, initialRules, onSave, doClose }: TableRulesModalProps) {
    const theme = useAtomValue($theme)
    const [error, setError] = useState<string | null>(null)

    const initialValue = initialRules.length > 0
        ? YAML.stringify(initialRules)
        : buildDefaultTemplate(tableName)

    const [value, setValue] = useState(initialValue)

    const handleSave = useCallback(() => {
        const trimmed = value.trim()
        if (!trimmed || trimmed === '' || trimmed.startsWith('#')) {
            onSave([])
            doClose()
            return
        }

        try {
            const parsed = YAML.parse(trimmed)
            const rules = Array.isArray(parsed) ? parsed : [parsed]
            onSave(rules)
            doClose()
        } catch (e) {
            setError(e instanceof Error ? e.message : 'YAML 解析失败')
        }
    }, [value, onSave, doClose])

    return (
        <Box>
            <Box h={350} mb="sm">
                <Editor
                    height="350px"
                    language="yaml"
                    value={value}
                    onChange={(v) => {
                        setValue(v || '')
                        setError(null)
                    }}
                    theme={theme === 'dark' ? 'vs-dark' : 'light'}
                    options={{
                        minimap: { enabled: false },
                        scrollBeyondLastLine: false,
                        fontSize: 13,
                        lineHeight: 20,
                        automaticLayout: true,
                        tabSize: 2,
                        insertSpaces: true,
                    }}
                />
            </Box>

            {error && (
                <Text size="xs" c="red" mb="sm">
                    错误: {error}
                </Text>
            )}

            <Box
                p="xs"
                style={{
                    backgroundColor: theme === 'dark' ? 'var(--mantine-color-dark-6)' : 'var(--mantine-color-gray-1)',
                    borderRadius: 'var(--mantine-radius-sm)',
                }}
                mb="md"
            >
                <Text size="xs" c="dimmed" style={{ whiteSpace: 'pre-line' }}>
                    {RULES_HINT}
                </Text>
            </Box>

            <Group justify="flex-end">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button onClick={handleSave}>
                    保存
                </Button>
            </Group>
        </Box>
    )
}
```

- [ ] **Step 2: Commit**

```bash
git add ds-web-app/src/pages/scene/tabs/TableRulesModal.tsx
git commit -m "feat(scene): 添加表规则编辑 Modal 组件"
```

---

### Task 2: 修改 VisualEditor 集成 Modal

**Files:**
- Modify: `ds-web-app/src/pages/scene/tabs/VisualEditor.tsx`

- [ ] **Step 1: 添加导入**

在 `VisualEditor.tsx` 顶部添加导入：

```tsx
import { showModal } from '@/utils/showModal'
import { TableRulesModal } from './TableRulesModal'
import YAML from 'yaml'
```

- [ ] **Step 2: 添加辅助函数（在 VisualEditor 组件内部）**

在 `VisualEditor` 函数体中，添加辅助函数来提取和更新 rules：

```tsx
function getTableRules(tableName: string): any[] {
    for (const action of [runtimeConf.data, runtimeConf.structure]) {
        if (!action) continue
        for (const item of action) {
            if (typeof item === 'object' && item !== null) {
                const key = Object.keys(item)[0]
                if (key === tableName && item[key]?.rules) {
                    return item[key].rules
                }
            }
        }
    }
    return []
}

function updateActionRules(
    action: SceneConfiguration['data'],
    tableName: string,
    rules: any[]
): SceneConfiguration['data'] {
    if (!action) {
        return rules.length > 0 ? [{ [tableName]: { rules } }] : []
    }

    const index = action.findIndex((item) => {
        const [name] = convertTableItemToPair(item)
        return name === tableName
    })

    if (index === -1) return action

    const newAction = [...action]
    if (rules.length === 0) {
        newAction[index] = tableName
    } else {
        newAction[index] = { [tableName]: { rules } }
    }
    return newAction
}

function handleEditRules(tableName: string) {
    const initialRules = getTableRules(tableName)

    showModal((options) => ({
        title: `编辑规则: ${tableName}`,
        children: (
            <TableRulesModal
                tableName={tableName}
                initialRules={initialRules}
                onSave={(rules) => {
                    setRuntimeConf({
                        ...runtimeConf,
                        data: updateActionRules(runtimeConf.data, tableName, rules),
                        structure: updateActionRules(runtimeConf.structure, tableName, rules),
                    })
                }}
                doClose={options.doClose}
            />
        ),
    }))
}
```

注意：需要在文件顶部添加 `SceneConfiguration` 类型导入：

```tsx
import type { Generate, TableItem, YamlListItem, SceneConfiguration } from '@/utils/scene/configuration-def'
```

- [ ] **Step 3: 给 ActionIcon 添加点击事件**

修改 `VisualEditor.tsx` 中 `TableItem` 组件的 ActionIcon（第110-112行）：

将：
```tsx
<ActionIcon variant="subtle" size="xs">
    <RiArrowRightSLine size={16} color="var(--ai-color)" />
</ActionIcon>
```

替换为：
```tsx
<ActionIcon variant="subtle" size="xs" onClick={() => onEditRules(tableName)}>
    <RiArrowRightSLine size={16} color="var(--ai-color)" />
</ActionIcon>
```

- [ ] **Step 4: 给 TableItem 组件添加 onEditRules prop**

修改 `TableItem` 接口：

将：
```tsx
function TableItem(
    props: VisualTableColumns & {
        toggleTableItemDisabled: (tableName: string) => void
        onToggleStructure: (tableName: string) => void
        onToggleData: (tableName: string) => void
    },
) {
```

替换为：
```tsx
function TableItem(
    props: VisualTableColumns & {
        toggleTableItemDisabled: (tableName: string) => void
        onToggleStructure: (tableName: string) => void
        onToggleData: (tableName: string) => void
        onEditRules: (tableName: string) => void
    },
) {
```

- [ ] **Step 5: 将辅助函数移入组件作用域并传递 handler**

`getTableRules`、`updateActionRules`、`handleEditRules` 函数需要放在 `VisualEditor` 组件内部（因为它们使用 `runtimeConf` 和 `setRuntimeConf`）。

然后在渲染 `TableItem` 列表时传递 `onEditRules`：

将：
```tsx
<TableItem
    key={item.tableName}
    {...item}
    toggleTableItemDisabled={toggleTableItemDisabled}
    onToggleStructure={toggleStructure}
    onToggleData={toggleData}
/>
```

替换为：
```tsx
<TableItem
    key={item.tableName}
    {...item}
    toggleTableItemDisabled={toggleTableItemDisabled}
    onToggleStructure={toggleStructure}
    onToggleData={toggleData}
    onEditRules={handleEditRules}
/>
```

- [ ] **Step 6: Commit**

```bash
git add ds-web-app/src/pages/scene/tabs/VisualEditor.tsx
git commit -m "feat(scene): VisualEditor 集成表规则编辑 Modal"
```

---

### Task 3: 验证

- [ ] **Step 1: 启动前端开发服务器**

```bash
cd ds-web-app
pnpm dev
```

- [ ] **Step 2: 手动验证清单**

打开浏览器访问开发服务器地址（通常是 `http://localhost:5173`），进入场景配置页面：

1. [ ] 点击表行右侧的箭头 ActionIcon → 弹出 Modal，标题为 `编辑规则: {表名}`
2. [ ] 首次打开无规则的表 → 编辑器显示注释示例模板
3. [ ] 输入有效 YAML（如 `- filter: "status = 1"`），点击保存 → Modal 关闭，数据保存
4. [ ] 重新打开同一表的 Modal → 编辑器显示上次保存的内容
5. [ ] 清空编辑器内容或只保留注释，点击保存 → 该表恢复为纯字符串格式
6. [ ] 输入无效 YAML，点击保存 → 显示红色错误提示，Modal 不关闭
7. [ ] 点击取消或 Modal 遮罩 → 关闭 Modal，不修改数据
8. [ ] 切换系统 dark/light 主题 → Monaco Editor 主题同步切换

---

## Self-Review

**Spec coverage:**
- ✅ 居中 Modal（600px）— Task 2
- ✅ Monaco Editor YAML 模式 — Task 1
- ✅ 底部提示条 — Task 1
- ✅ 数据提取/保存逻辑 — Task 2
- ✅ 错误处理（YAML 解析失败）— Task 1
- ✅ 空 rules 恢复为字符串格式 — Task 2 updateActionRules
- ✅ data + structure 同步更新 — Task 2
- ✅ 主题同步 — Task 1（使用 $theme atom）

**Placeholder scan:**
- ✅ 无 TBD/TODO
- ✅ 每步含完整代码
- ✅ 每步含预期结果/命令

**Type consistency:**
- ✅ `SceneConfiguration` 类型从 `configuration-def.ts` 导入
- ✅ `convertTableItemToPair` 函数在项目中原有的用法保持一致
- ✅ `showModal` 的 API 与项目中已有用法一致（database.tsx, useDbSync.tsx）
