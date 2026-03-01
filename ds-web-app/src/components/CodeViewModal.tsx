import { useCopy } from '@/hooks/useCopy'
import { $theme } from '@/store/ui'
import { ActionIcon, Box, Tooltip } from '@mantine/core'
import { Editor } from '@monaco-editor/react'
import { RiFileCopyLine } from '@remixicon/react'
import { useAtomValue } from 'jotai'

// 文件内容查看弹窗组件
export function CodeViewModal({ code, language }: { code: string; language: string }) {
    const { copied, copy } = useCopy()
    const theme = useAtomValue($theme)

    return (
        <Box pos="relative" h={500}>
            <Editor
                height="500px"
                language={language}
                value={code || ''}
                theme={theme === 'dark' ? 'vs-dark' : 'light'}
                options={{
                    readOnly: true,
                    minimap: { enabled: false },
                    scrollBeyondLastLine: false,
                    fontSize: 13,
                    lineHeight: 20,
                    automaticLayout: true,
                    scrollbar: {
                        vertical: 'visible',
                        horizontal: 'visible',
                        useShadows: false,
                        verticalHasArrows: false,
                        horizontalHasArrows: false,
                    },
                    overviewRulerLanes: 0,
                    hideCursorInOverviewRuler: true,
                    overviewRulerBorder: false,
                    unicodeHighlight: {
                        invisibleCharacters: false,
                        ambiguousCharacters: false,
                    },
                }}
            />

            {/* 悬浮复制按钮 */}
            <Box pos="absolute" bottom={16} right={16} style={{ zIndex: 10 }}>
                <Tooltip label={copied ? '已复制!' : '复制全部内容'} position="left">
                    <ActionIcon
                        size="lg"
                        color={copied ? 'green' : 'blue'}
                        onClick={() => copy(code || '')}
                        className="shadow-lg hover:scale-110 transition-transform"
                    >
                        <RiFileCopyLine size={18} color="var(--ai-color)" />
                    </ActionIcon>
                </Tooltip>
            </Box>
        </Box>
    )
}
