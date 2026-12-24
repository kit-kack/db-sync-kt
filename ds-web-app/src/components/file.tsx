import { fileApis, type FileItem as FileItemType, type FileKind } from '@/api/file'
import { useCopy } from '@/hooks/useCopy'
import { $theme } from '@/store/ui'
import { formatFileSize, formatTime } from '@/utils/misc'
import {
    ActionIcon,
    Box,
    Center,
    Group,
    LoadingOverlay,
    Menu,
    Modal,
    ScrollArea,
    Stack,
    Text,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import { Editor } from '@monaco-editor/react'
import {
    RiArrowLeftRightLine,
    RiDownloadLine,
    RiEyeLine,
    RiFileCopyLine,
    RiFileTextLine,
} from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useAtomValue } from 'jotai'
import { forwardRef, useEffect, useImperativeHandle, useMemo, useState } from 'react'
import { DiffViewerModal } from './diff/DiffViewerModal'

// 文件内容查看弹窗组件
function FileContentModal({
    opened,
    onClose,
    filename,
    sceneId,
    domain,
    kind = 'sql',
}: {
    opened: boolean
    onClose: () => void
    filename: string | null
    sceneId: string
    domain: string
    kind?: FileKind
}) {
    const { copied, copy } = useCopy()
    const theme = useAtomValue($theme)

    const { data: content, loading } = useRequest(
        async () => {
            if (!filename) return null
            return await fileApis.content(sceneId, domain, filename, kind)
        },
        {
            refreshDeps: [filename, sceneId, domain, kind],
            ready: opened && !!filename,
        },
    )

    return (
        <Modal
            opened={opened}
            onClose={onClose}
            title={
                <Group gap="xs">
                    <ThemeIcon size="sm" variant="light" color="blue">
                        <RiFileTextLine size={14} color="var(--ti-color)" />
                    </ThemeIcon>
                    <Text fw={500}>{filename}</Text>
                </Group>
            }
            size="max(50vw, 400px)"
            centered
        >
            <Box pos="relative" h={500}>
                <LoadingOverlay visible={loading} />
                {content !== undefined && (
                    <>
                        <Editor
                            height="500px"
                            language="sql"
                            value={content || ''}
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
                                    onClick={() => copy(content || '')}
                                    className="shadow-lg hover:scale-110 transition-transform"
                                    disabled={!content}
                                >
                                    <RiFileCopyLine size={18} color="var(--ai-color)" />
                                </ActionIcon>
                            </Tooltip>
                        </Box>
                    </>
                )}
            </Box>
        </Modal>
    )
}

// 文件项组件
function FileItem({
    file,
    onView,
    sceneId,
    domain,
}: {
    file: FileItemType
    onView: () => void
    sceneId: string
    domain: string
}) {
    // 检查文件名是否包含 ●latest●
    const isLatest = file.isLatest
    const isDiff = file.kind === 'diff'
    const containerClass = isDiff
        ? `relative p-2 group transition-colors cursor-pointer ${
              isLatest
                  ? 'rounded-lg border bg-violet-50 dark:bg-violet-950/35 border-violet-300 dark:border-violet-700 hover:bg-violet-100 dark:hover:bg-violet-900/35'
                  : 'rounded-md hover:bg-violet-50/50 dark:hover:bg-violet-950/15'
          }`
        : `relative p-2 rounded-md group transition-colors cursor-pointer ${
              isLatest
                  ? 'bg-blue-50 dark:bg-blue-900/20 border-2 border-blue-200 dark:border-blue-800 hover:bg-blue-100 dark:hover:bg-blue-900/30'
                  : 'hover:bg-gray-50 dark:hover:bg-gray-800'
          }`

    return (
        <Group
            justify="space-between"
            wrap="nowrap"
            className={containerClass}
            onClick={(e) => {
                if (e.target instanceof HTMLElement && e.target.closest('.file-view-action')) {
                    onView()
                }
            }}
        >
            <div className="flex-1 min-w-0 file-view-action">
                <Group gap="xs" wrap="nowrap">
                    <ThemeIcon
                        size={isDiff && isLatest ? 'md' : 'sm'}
                        radius={isDiff && isLatest ? 'md' : 'sm'}
                        variant="light"
                        color={isDiff ? 'violet' : isLatest ? 'blue' : 'gray'}
                    >
                        {isDiff ? (
                            <RiArrowLeftRightLine size={15} color="var(--ti-color)" />
                        ) : (
                            <RiFileTextLine size={14} color="var(--ti-color)" />
                        )}
                    </ThemeIcon>
                    <div className="flex-1 min-w-0">
                        <Group gap={6} align="center" wrap="nowrap">
                            <Text
                                size="xs"
                                fw={isLatest ? 600 : 500}
                                c={isLatest ? (isDiff ? 'violet' : 'blue') : undefined}
                                className="min-w-0 flex-1 break-words"
                                title={file.filename}
                            >
                                {file.filename}
                            </Text>
                        </Group>
                        <Group gap="xs" align="center">
                            {isDiff ? (
                                <span
                                    className={`inline-flex shrink-0 items-center rounded-full border px-1.5 py-px text-[10px] leading-4 ${
                                        isLatest
                                            ? 'border-violet-300/80 bg-violet-100 text-violet-700 dark:border-violet-600/70 dark:bg-violet-900/50 dark:text-violet-200'
                                            : 'border-violet-200/50 bg-transparent text-violet-600/80 dark:border-violet-900/60 dark:text-violet-300/70'
                                    }`}
                                >
                                    DIFF
                                </span>
                            ) : (
                                <Text size="xs" c="dimmed">
                                    {formatFileSize(file.size)}
                                </Text>
                            )}
                            <Text size="xs" c="dimmed">
                                {formatTime(file.time)}
                            </Text>
                        </Group>
                    </div>
                </Group>
            </div>

            {isDiff ? (
                <Group
                    gap="xs"
                    className="absolute right-2 top-1/2 -translate-y-1/2 opacity-0 group-hover:opacity-100 transition-opacity"
                >
                    <Tooltip label="查看差异">
                        <ActionIcon
                            size="sm"
                            variant="subtle"
                            aria-label="查看差异"
                            onClick={(e) => {
                                e.stopPropagation()
                                onView()
                            }}
                        >
                            <RiEyeLine size={15} color="var(--ai-color)" />
                        </ActionIcon>
                    </Tooltip>
                </Group>
            ) : (
                <Group
                    gap="xs"
                    className="file-action absolute right-2 top-1/2 -translate-y-1/2 opacity-0 group-hover:opacity-100 transition-opacity"
                >
                    <Tooltip label="下载">
                        <FileDownAction
                            filename={file.filename}
                            kind={file.kind}
                            sceneId={sceneId}
                            domain={domain}
                        />
                    </Tooltip>
                </Group>
            )}
        </Group>
    )
}

function FileDownAction({
    filename,
    kind,
    sceneId,
    domain,
}: {
    filename: string
    kind: FileKind
    sceneId: string
    domain: string
}) {
    const fileDownloadNameList = useMemo(() => {
        let result: string[]
        // diff 文件命名格式为 [yyyy-MM-dd]-(identifier)-diff.json
        if (kind === 'diff') {
            const parts = filename.split('-')
            const date = parts.length >= 3 ? parts[0] + '-' + parts[1] + '-' + parts[2] : null
            result = date
                ? ['diff.json', `${date}.json`, `${date}-diff`, filename]
                : [filename]
        } else {
            // 分析filename 格式为 [yyyy-MM-dd]-(identifier)-[kind].sql
            const list = filename.split('-')
            if (list.length !== 5) {
                result = [filename]
            } else {
                const date = list[0] + '-' + list[1] + '-' + list[2]
                result = [`${list[4]}`, `${date}.sql`, `${date}-${list[4]}`, filename]
            }
        }
        return result.map((f) => ({
            content: f,
            value: f,
        }))
    }, [filename, kind])

    return (
        <Menu>
            <Menu.Target>
                <ActionIcon size="sm" variant="subtle">
                    <RiDownloadLine size={14} color="var(--ai-color)" />
                </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown className="file-action">
                {fileDownloadNameList.map((item) => (
                    <Menu.Item
                        key={item.value}
                        onClick={() => {
                            // 执行下载
                            fileApis.download(sceneId, domain, filename, kind, item.content)
                        }}
                    >
                        {item.content}
                    </Menu.Item>
                ))}
            </Menu.Dropdown>
        </Menu>
    )
}

export interface FileListRef {
    /** 刷新文件列表 */
    refresh: () => void
}

export interface FileListProps {
    /** 场景ID */
    sceneId: string
    /** 领域模块 */
    domain: string
}

// 文件列表组件
export const FileList = forwardRef<FileListRef, FileListProps>(({ sceneId, domain }, ref) => {
    const [modalOpened, setModalOpened] = useState(false)
    const [selectedFile, setSelectedFile] = useState<FileItemType | null>(null)

    const {
        data: files,
        loading,
        refresh,
    } = useRequest(async () => fileApis.listFiles(sceneId, domain), {
        refreshDeps: [sceneId, domain],
    })

    // 暴露刷新方法给父组件
    useImperativeHandle(ref, () => ({
        refresh,
    }))

    // 当 sceneId 变化时，重置弹窗状态
    useEffect(() => {
        setModalOpened(false)
        setSelectedFile(null)
    }, [sceneId])

    const handleView = (file: FileItemType) => {
        setSelectedFile(file)
        setModalOpened(true)
    }

    const isDiff = selectedFile?.kind === 'diff'

    return (
        <>
            <Stack gap="xs" h="100%">
                <ScrollArea className="flex-1">
                    <Stack gap="xs" px="md" pb="md">
                        {loading ? (
                            <Center py="xl">
                                <Text size="sm" c="dimmed">
                                    加载中...
                                </Text>
                            </Center>
                        ) : files && files.length > 0 ? (
                            files.map((file) => (
                                <FileItem
                                    key={file.filename}
                                    file={file}
                                    onView={() => handleView(file)}
                                    sceneId={sceneId}
                                    domain={domain}
                                />
                            ))
                        ) : (
                            <Center py="xl">
                                <Text size="sm" c="dimmed">
                                    暂无文件
                                </Text>
                            </Center>
                        )}
                    </Stack>
                </ScrollArea>
            </Stack>

            {isDiff ? (
                <DiffViewerModal
                    opened={modalOpened}
                    onClose={() => setModalOpened(false)}
                    filename={selectedFile?.filename ?? null}
                    sceneId={sceneId}
                    domain={domain}
                />
            ) : (
                <FileContentModal
                    opened={modalOpened}
                    onClose={() => setModalOpened(false)}
                    filename={selectedFile?.filename ?? null}
                    kind="sql"
                    sceneId={sceneId}
                    domain={domain}
                />
            )}
        </>
    )
})

FileList.displayName = 'FileList'
