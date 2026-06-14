import { $theme } from '@/store/ui'
import { Anchor, Button, Group, Stack, Text } from '@mantine/core'
import { Editor } from '@monaco-editor/react'
import { useAtomValue } from 'jotai'
import { useCallback, useRef, useState } from 'react'
import YAML from 'yaml'

export interface TableConfModalProps {
    tableName: string
    initialConf: object
    onSave: (conf: object) => void
    doClose: () => void
}

function buildInitialValue(tableName: string, conf: object): string {
    if (conf && Object.keys(conf).length > 0) {
        return YAML.stringify(conf)
    }
    return `\
# 在此编辑 ${tableName} 的规则
rules:
  # 示例： 
  # -keys: id
  
\
`
}

function isEmptyOrCommentOnly(value: string): boolean {
    const lines = value.split('\n')
    return lines.every((line) => line.trim() === '' || line.trim().startsWith('#'))
}

const EDITOR_OPTIONS = {
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    fontSize: 13,
    lineHeight: 20,
    automaticLayout: true,
    tabSize: 2,
    insertSpaces: true,
} as const

export function TableConfModal({ tableName, initialConf, onSave, doClose }: TableConfModalProps) {
    const theme = useAtomValue($theme)
    const editorRef = useRef<string>(buildInitialValue(tableName, initialConf))
    const [error, setError] = useState<string | null>(null)

    const handleEditorChange = useCallback(
        (value: string | undefined) => {
            editorRef.current = value ?? ''
            if (error !== null) {
                setError(null)
            }
        },
        [error],
    )

    const handleSave = useCallback(() => {
        const trimmed = editorRef.current.trim()

        if (trimmed.length === 0 || isEmptyOrCommentOnly(trimmed)) {
            onSave({})
            doClose()
            return
        }

        try {
            onSave(YAML.parse(trimmed))
            doClose()
        } catch (e) {
            const message = e instanceof Error ? e.message : 'YAML 解析失败'
            setError(message)
        }
    }, [onSave, doClose])

    const editorTheme = theme === 'dark' ? 'vs-dark' : 'light'
    const tipBg = theme === 'dark' ? 'var(--mantine-color-dark-6)' : 'var(--mantine-color-gray-1)'

    return (
        <Stack gap="md">
            <Editor
                height="350px"
                language="yaml"
                defaultValue={editorRef.current}
                theme={editorTheme}
                options={EDITOR_OPTIONS}
                onChange={handleEditorChange}
            />

            {error && (
                <Text size="sm" c="red">
                    {error}
                </Text>
            )}

            <Text
                size="xs"
                c="dimmed"
                style={{
                    backgroundColor: tipBg,
                    padding: '8px 12px',
                    borderRadius: '4px',
                    whiteSpace: 'pre-line',
                }}
            >
                一些可用规则:
                <Anchor href="/docs/guide/rules/primary-keys-rule.html" target="_blank">
                    keys
                </Anchor>
                ,{' '}
                <Anchor href="/docs/guide/rules/pass-rule.html" target="_blank">
                    pass
                </Anchor>
                ,{' '}
                <Anchor href="/docs/guide/rules/ignore-rule.html" target="_blank">
                    ignore
                </Anchor>
                ,{' '}
                <Anchor href="/docs/guide/rules/generate-rule.html" target="_blank">
                    gen
                </Anchor>
                ,{' '}
                <Anchor href="/docs/guide/rules/group-rule.html" target="_blank">
                    group
                </Anchor>
                ,{' '}
                <Anchor href="/docs/guide/rules/relation-rule.html" target="_blank">
                    ref
                </Anchor>
                ,{' '}
                <Anchor href="/docs/guide/rules/filter-rule.html" target="_blank">
                    filter
                </Anchor>
            </Text>

            <Group justify="flex-end" gap="sm">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button onClick={handleSave}>保存</Button>
            </Group>
        </Stack>
    )
}
