import { fileApis } from '@/api/file'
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
import { RiDownloadLine, RiFileCopyLine, RiFileTextLine } from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useAtomValue } from 'jotai'
import { forwardRef, useEffect, useImperativeHandle, useMemo, useState } from 'react'

// 文件内容查看弹窗组件
function FileContentModal({
    opened,
    onClose,
    filename,
    sceneId,
    domain,
}: {
    opened: boolean
    onClose: () => void
    filename: string | null
    sceneId: string
    domain: string
}) {
    const { copied, copy } = useCopy()
    const theme = useAtomValue($theme)

    const { data: content, loading } = useRequest(
        async () => {
            if (!filename) return null
            return await fileApis.content(sceneId, domain, filename)
        },
        {
            refreshDeps: [filename, sceneId, domain],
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
            size="xl"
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
    file: { filename: string; time: number; size: number }
    onView: () => void
    sceneId: string
    domain: string
}) {
    // 检查文件名是否包含 ●latest●
    const isLatest = file.filename.includes('●latest●')

    return (
        <Group
            justify="space-between"
            className={`p-2 rounded-md group transition-colors cursor-pointer ${
                isLatest
                    ? 'bg-blue-50 dark:bg-blue-900/20 border-2 border-blue-200 dark:border-blue-800 hover:bg-blue-100 dark:hover:bg-blue-900/30'
                    : 'hover:bg-gray-50 dark:hover:bg-gray-800'
            }`}
            onClick={(e) => {
                if (e.target instanceof HTMLElement && e.target.closest('.file-view-action')) {
                    onView()
                }
            }}
        >
            <div className="flex-1 min-w-0 file-view-action">
                <Group gap="xs">
                    <ThemeIcon size="sm" variant="light" color={isLatest ? 'blue' : 'gray'}>
                        <RiFileTextLine size={14} color="var(--ti-color)" />
                    </ThemeIcon>
                    <div className="flex-1 min-w-0">
                        <Group gap="xs" align="center">
                            <Text
                                size="xs"
                                fw={isLatest ? 600 : 500}
                                truncate
                                c={isLatest ? 'blue' : undefined}
                                className="flex-1"
                            >
                                {file.filename}
                            </Text>
                        </Group>
                        <Group gap="xs">
                            <Text size="xs" c="dimmed">
                                {formatFileSize(file.size)}
                            </Text>
                            <Text size="xs" c="dimmed">
                                {formatTime(file.time)}
                            </Text>
                        </Group>
                    </div>
                </Group>
            </div>

            <Group
                gap="xs"
                className="file-action opacity-0 group-hover:opacity-100 transition-opacity"
            >
                <Tooltip label="下载">
                    <FileDownAction filename={file.filename} sceneId={sceneId} domain={domain} />
                </Tooltip>
            </Group>
        </Group>
    )
}

function FileDownAction({
    filename,
    sceneId,
    domain,
}: {
    filename: string
    sceneId: string
    domain: string
}) {
    const fileDownloadNameList = useMemo(() => {
        // 分析filename 格式为 [yyyy-MM-dd]-(identifier)-[kind].sql
        const list = filename.split('-')
        let result: string[]
        if (list.length !== 5) {
            result = [filename]
        } else {
            const date = list[0] + '-' + list[1] + '-' + list[2]
            result = [`${list[4]}`, `${date}.sql`, `${date}-${list[4]}`, filename]
        }
        return result.map((f) => ({
            content: f,
            value: f,
        }))
    }, [filename])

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
                            fileApis.download(sceneId, domain, filename, item.content)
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
    const [selectedFilename, setSelectedFilename] = useState<string | null>(null)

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
        setSelectedFilename(null)
    }, [sceneId])

    const handleView = (filename: string) => {
        setSelectedFilename(filename)
        setModalOpened(true)
    }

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
                                    onView={() => handleView(file.filename)}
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

            <FileContentModal
                opened={modalOpened}
                onClose={() => setModalOpened(false)}
                filename={selectedFilename}
                sceneId={sceneId}
                domain={domain}
            />
        </>
    )
})

FileList.displayName = 'FileList'
