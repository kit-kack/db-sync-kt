import { sceneApis } from '@/api/scene'
import type { SceneVersion } from '@/api/scene'
import { $theme } from '@/store/ui'
import { showModal } from '@/utils/showModal'
import { DiffEditor, Editor } from '@monaco-editor/react'
import {
    Badge,
    Box,
    Button,
    Center,
    Group,
    Loader,
    Menu,
    ScrollArea,
    SegmentedControl,
    Stack,
    Text,
} from '@mantine/core'
import { modals } from '@mantine/modals'
import { notifications } from '@mantine/notifications'
import {
    RiArrowDownSLine,
    RiArrowGoBackLine,
    RiDeleteBinLine,
    RiRefreshLine,
    RiSparklingLine,
} from '@remixicon/react'
import { useAtomValue } from 'jotai'
import { useCallback, useEffect, useMemo, useState } from 'react'

export interface SceneVersionModalOptions {
    sceneId: string
    canEdit: boolean
    /** 将版本配置覆盖到本地编辑状态（不保存到服务端） */
    onApplyLocal?: (version: SceneVersion) => void | Promise<void>
}

/** 打开场景历史版本弹窗 */
export function showSceneVersionModal(options: SceneVersionModalOptions) {
    return showModal(({ doClose }) => ({
        title: '历史版本',
        size: 'min(1120px, 94vw)',
        padding: 'lg',
        children: (
            <SceneVersionModal
                sceneId={options.sceneId}
                canEdit={options.canEdit}
                onApplyLocal={options.onApplyLocal}
                doClose={doClose}
            />
        ),
    }))
}

function formatTime(time?: string) {
    if (!time) return ''
    const normalized = time.includes('T') ? time : time.replace(' ', 'T')
    const date = new Date(normalized)
    if (Number.isNaN(date.getTime())) return time
    const pad = (value: number) => String(value).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
        date.getHours(),
    )}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function formatCompactTime(time?: string) {
    if (!time) return ''
    const normalized = time.includes('T') ? time : time.replace(' ', 'T')
    const date = new Date(normalized)
    if (Number.isNaN(date.getTime())) return time
    const pad = (value: number) => String(value).padStart(2, '0')
    const text = `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(
        date.getMinutes(),
    )}`
    return date.getFullYear() === new Date().getFullYear()
        ? text
        : `${date.getFullYear()}-${text}`
}

function SceneVersionModal(
    props: Readonly<SceneVersionModalOptions & { doClose: () => void }>,
) {
    const { sceneId, canEdit, onApplyLocal, doClose } = props
    const theme = useAtomValue($theme)
    const [versions, setVersions] = useState<SceneVersion[]>([])
    const [listLoading, setListLoading] = useState(false)
    const [selectedNo, setSelectedNo] = useState<number | null>(null)
    const [detail, setDetail] = useState<SceneVersion | null>(null)
    const [detailLoading, setDetailLoading] = useState(false)
    const [previousDetail, setPreviousDetail] = useState<SceneVersion | null>(null)
    const [latestDetail, setLatestDetail] = useState<SceneVersion | null>(null)
    const [compareMode, setCompareMode] = useState<'view' | 'previous' | 'latest'>('previous')
    const [actionLoading, setActionLoading] = useState<'apply' | 'delete' | null>(null)
    const [refreshNonce, setRefreshNonce] = useState(0)
    const [aiSummaries, setAiSummaries] = useState<Record<string, string>>({})
    const [aiErrors, setAiErrors] = useState<Record<string, string>>({})
    const [aiLoadingKey, setAiLoadingKey] = useState<string | null>(null)

    const latestVersion = useMemo(
        () => versions.find((item) => item.current) ?? versions[0],
        [versions],
    )

    const loadVersions = useCallback(
        async (preferVersionNo?: number) => {
            setListLoading(true)
            try {
                const list = await sceneApis.listSceneVersions(sceneId)
                setVersions(list)
                const currentNo = list.find((item) => item.current)?.versionNo ?? list[0]?.versionNo
                setSelectedNo((prev) => {
                    const target = preferVersionNo ?? prev ?? currentNo
                    if (target != null && list.some((item) => item.versionNo === target)) {
                        return target
                    }
                    return currentNo ?? null
                })
                setRefreshNonce((value) => value + 1)
            } catch (error) {
                // 错误提示由 axios 拦截器统一处理
            } finally {
                setListLoading(false)
            }
        },
        [sceneId],
    )

    useEffect(() => {
        void loadVersions()
    }, [loadVersions])

    // 加载所选版本详情
    useEffect(() => {
        if (selectedNo == null) {
            setDetail(null)
            return
        }
        let cancelled = false
        setDetailLoading(true)
        sceneApis
            .getSceneVersion(sceneId, selectedNo)
            .then((result) => {
                if (!cancelled) {
                    setDetail(result)
                }
            })
            .catch(() => {
                if (!cancelled) {
                    setDetail(null)
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setDetailLoading(false)
                }
            })
        return () => {
            cancelled = true
        }
    }, [sceneId, selectedNo, refreshNonce])

    const selected = detail && detail.versionNo === selectedNo ? detail : null
    const previousVersion = useMemo(() => {
        if (!selected) return undefined
        return versions.find((item) => item.versionNo < selected.versionNo)
    }, [selected, versions])

    // “与上一版本对比”需要获取所选版本的上一版本配置
    useEffect(() => {
        if (compareMode !== 'previous' || !selected || !previousVersion) {
            setPreviousDetail(null)
            return
        }
        let cancelled = false
        sceneApis
            .getSceneVersion(sceneId, previousVersion.versionNo)
            .then((result) => {
                if (!cancelled) {
                    setPreviousDetail(result)
                }
            })
            .catch(() => {
                if (!cancelled) {
                    setPreviousDetail(null)
                }
            })
        return () => {
            cancelled = true
        }
    }, [compareMode, selected, previousVersion, sceneId, refreshNonce])

    // “与当前对比”需要获取当前（最新）版本配置
    useEffect(() => {
        if (compareMode !== 'latest' || !selected) {
            setLatestDetail(null)
            return
        }
        if (!latestVersion || selected.versionNo === latestVersion.versionNo) {
            setLatestDetail(null)
            return
        }
        let cancelled = false
        sceneApis
            .getSceneVersion(sceneId, latestVersion.versionNo)
            .then((result) => {
                if (!cancelled) {
                    setLatestDetail(result)
                }
            })
            .catch(() => {
                if (!cancelled) {
                    setLatestDetail(null)
                }
            })
        return () => {
            cancelled = true
        }
    }, [compareMode, selected, latestVersion, sceneId, refreshNonce])

    const aiPair = useMemo(() => {
        if (!selected) return null
        if (compareMode === 'latest') {
            if (!latestVersion || selected.versionNo === latestVersion.versionNo) {
                return null
            }
            return { from: selected.versionNo, to: latestVersion.versionNo }
        }
        if (!previousVersion) return null
        return { from: previousVersion.versionNo, to: selected.versionNo }
    }, [selected, compareMode, latestVersion, previousVersion])
    const pairKey = aiPair ? `${aiPair.from}-${aiPair.to}` : null
    const currentAiSummary = pairKey ? aiSummaries[pairKey] : undefined
    const currentAiError = pairKey ? aiErrors[pairKey] ?? null : null
    const monacoTheme = theme === 'dark' ? 'vs-dark' : 'light'
    const monacoOptions = {
        readOnly: true,
        minimap: { enabled: false },
        scrollBeyondLastLine: false,
        fontSize: 13,
        lineHeight: 20,
        automaticLayout: true,
        scrollbar: {
            vertical: 'visible' as const,
            horizontal: 'visible' as const,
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
    }

    function handleApplyLocal() {
        if (!selected || !canEdit) return
        const targetNo = selected.versionNo
        const target = selected
        modals.openConfirmModal({
            title: '覆盖到本地',
            centered: true,
            children: (
                <Text size="sm">
                    确定用历史版本{' '}
                    <Text component="span" fw={500}>
                        v{targetNo}
                    </Text>{' '}
                    覆盖当前本地配置吗？只覆盖本地编辑区，不会自动保存；当前未保存的修改将被覆盖。
                </Text>
            ),
            labels: { confirm: '覆盖到本地', cancel: '取消' },
            confirmProps: { color: 'orange' },
            onConfirm: async () => {
                setActionLoading('apply')
                try {
                    await onApplyLocal?.(target)
                    notifications.show({
                        title: '已覆盖到本地',
                        message: `历史版本 v${targetNo} 已覆盖到本地配置，尚未保存`,
                    })
                    doClose()
                } catch (error) {
                    // 错误提示由 axios 拦截器统一处理
                } finally {
                    setActionLoading(null)
                }
            },
        })
    }

    function handleDelete() {
        if (!selected || !canEdit || selected.current) return
        const targetNo = selected.versionNo
        modals.openConfirmModal({
            title: '删除历史版本',
            centered: true,
            children: (
                <Text size="sm">
                    确定删除历史版本{' '}
                    <Text component="span" fw={500}>
                        v{targetNo}
                    </Text>{' '}
                    吗？删除后不可恢复。
                </Text>
            ),
            labels: { confirm: '删除', cancel: '取消' },
            confirmProps: { color: 'red' },
            onConfirm: async () => {
                setActionLoading('delete')
                try {
                    await sceneApis.deleteSceneVersion(sceneId, targetNo)
                    notifications.show({
                        title: '删除成功',
                        message: `历史版本 v${targetNo} 已删除`,
                    })
                    await loadVersions(latestVersion?.versionNo)
                } catch (error) {
                    // 错误提示由 axios 拦截器统一处理
                } finally {
                    setActionLoading(null)
                }
            },
        })
    }

    async function handleAnalyzeAi(regenerate = false) {
        if (!aiPair) return
        const { from, to } = aiPair
        const key = `${from}-${to}`
        setAiLoadingKey(key)
        setAiErrors((prev) => {
            if (!(key in prev)) return prev
            const next = { ...prev }
            delete next[key]
            return next
        })
        try {
            const result = await sceneApis.generateSceneVersionAiDiff(
                sceneId,
                from,
                to,
                regenerate,
            )
            setAiSummaries((prev) => ({ ...prev, [key]: result.summary }))
        } catch (error) {
            setAiErrors((prev) => ({
                ...prev,
                [key]: error instanceof Error ? error.message : '生成失败，请稍后重试',
            }))
        } finally {
            setAiLoadingKey((prev) => (prev === key ? null : prev))
        }
    }

    // 查看版本时按需生成 AI 差异说明，不落库
    useEffect(() => {
        if (!selected || !aiPair || !pairKey) return
        if (aiSummaries[pairKey] !== undefined || aiErrors[pairKey] !== undefined) return
        if (aiLoadingKey === pairKey) return
        void handleAnalyzeAi(false)
    }, [selected, aiPair, pairKey, aiSummaries, aiErrors, aiLoadingKey])

    return (
        <Stack
            gap="sm"
            style={{ height: 'min(640px, calc(100vh - 220px))', minHeight: 420 }}
        >
            <Group justify="space-between" align="center">
                <Text size="xs" c="dimmed">
                    每次保存场景配置都会自动生成历史版本；可查看配置内容、对比并将历史版本覆盖到本地，AI 差异说明在查看版本时生成。
                </Text>
                <Button
                    size="xs"
                    variant="light"
                    leftSection={<RiRefreshLine size={14} />}
                    loading={listLoading}
                    onClick={() => void loadVersions()}
                >
                    刷新
                </Button>
            </Group>

            <Box style={{ display: 'flex', gap: 12, flex: 1, minHeight: 0 }}>
                <Box
                    style={{
                        width: 236,
                        flexShrink: 0,
                        border: '1px solid var(--mantine-color-default-border)',
                        borderRadius: 'var(--mantine-radius-md)',
                        overflow: 'hidden',
                        display: 'flex',
                        flexDirection: 'column',
                    }}
                >
                    <Group
                        justify="space-between"
                        align="center"
                        px={10}
                        py={8}
                        style={{
                            flexShrink: 0,
                            borderBottom: '1px solid var(--mantine-color-default-border)',
                        }}
                    >
                        <Text size="xs" c="dimmed">
                            版本记录
                        </Text>
                        <Text size="xs" c="dimmed">
                            {versions.length} 个
                        </Text>
                    </Group>
                    <Box style={{ flex: 1, minHeight: 0 }}>
                    <ScrollArea h="100%" type="auto" offsetScrollbars scrollbarSize={6}>
                        <Stack gap={4} p={6}>
                            {listLoading && versions.length === 0 && (
                                <Center py="xl">
                                    <Loader size="sm" />
                                </Center>
                            )}
                            {!listLoading && versions.length === 0 && (
                                <Center py="xl">
                                    <Text size="xs" c="dimmed">
                                        暂无历史版本，保存配置后会自动生成
                                    </Text>
                                </Center>
                            )}
                            {versions.map((version) => {
                                const active = version.versionNo === selectedNo
                                return (
                                    <Box
                                        key={version.versionNo}
                                        component="button"
                                        type="button"
                                        aria-pressed={active}
                                        onClick={() => setSelectedNo(version.versionNo)}
                                        className={
                                            active
                                                ? undefined
                                                : 'hover:bg-[var(--mantine-color-default-hover)]'
                                        }
                                        style={{
                                            display: 'block',
                                            width: '100%',
                                            margin: 0,
                                            padding: '7px 8px',
                                            textAlign: 'left',
                                            color: 'inherit',
                                            fontFamily: 'inherit',
                                            cursor: 'pointer',
                                            borderRadius: 'var(--mantine-radius-sm)',
                                            border: active
                                                ? '1px solid var(--mantine-primary-color-filled)'
                                                : '1px solid transparent',
                                            backgroundColor: active
                                                ? 'var(--mantine-primary-color-light)'
                                                : 'transparent',
                                            transition:
                                                'background-color 120ms ease, border-color 120ms ease',
                                        }}
                                    >
                                        <Group justify="space-between" gap={4} wrap="nowrap">
                                            <Group gap={6} wrap="nowrap" align="center">
                                                <Text size="sm" fw={600}>
                                                    v{version.versionNo}
                                                </Text>
                                                {version.current && (
                                                    <Badge size="xs" variant="light" color="green" radius="sm">
                                                        当前
                                                    </Badge>
                                                )}
                                            </Group>
                                            <Text
                                                size="xs"
                                                c="dimmed"
                                                title={formatTime(version.createTime)}
                                                style={{ flexShrink: 0, fontVariantNumeric: 'tabular-nums' }}
                                            >
                                                {formatCompactTime(version.createTime)}
                                            </Text>
                                        </Group>
                                        <Text
                                            size="xs"
                                            c="dimmed"
                                            truncate
                                            mt={3}
                                            title={[version.remark, version.operator]
                                                .filter(Boolean)
                                                .join(' · ')}
                                        >
                                            {version.remark || '配置变更'}
                                            {version.operator ? ` · ${version.operator}` : ''}
                                        </Text>
                                    </Box>
                                )
                            })}
                        </Stack>
                    </ScrollArea>
                    </Box>
                </Box>

                <Box
                    style={{
                        flex: 1,
                        minWidth: 0,
                        minHeight: 0,
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 8,
                    }}
                >
                    {selected ? (
                        <>
                            <Group justify="flex-end" align="center" wrap="wrap" gap={8}>
                                <Group gap={8}>
                                    <SegmentedControl
                                        size="xs"
                                        value={compareMode}
                                        onChange={(value) =>
                                            setCompareMode(
                                                value as 'view' | 'previous' | 'latest',
                                            )
                                        }
                                        data={[
                                            { label: '配置内容', value: 'view' },
                                            { label: '与上一版本对比', value: 'previous' },
                                            { label: '与当前对比', value: 'latest' },
                                        ]}
                                    />
                                    {canEdit && !selected.current && (
                                        <Group gap={0} wrap="nowrap">
                                            <Button
                                                size="xs"
                                                color="orange"
                                                leftSection={<RiArrowGoBackLine size={14} />}
                                                loading={actionLoading === 'apply'}
                                                onClick={handleApplyLocal}
                                                style={{
                                                    borderTopRightRadius: 0,
                                                    borderBottomRightRadius: 0,
                                                }}
                                            >
                                                覆盖到本地
                                            </Button>
                                            <Menu position="bottom-end" withArrow shadow="md" width={150}>
                                                <Menu.Target>
                                                    <Button
                                                        size="xs"
                                                        color="orange"
                                                        px={7}
                                                        aria-label="更多版本操作"
                                                        style={{
                                                            borderTopLeftRadius: 0,
                                                            borderBottomLeftRadius: 0,
                                                            borderLeft:
                                                                '1px solid var(--mantine-color-orange-7)',
                                                        }}
                                                    >
                                                        <RiArrowDownSLine size={14} />
                                                    </Button>
                                                </Menu.Target>
                                                <Menu.Dropdown>
                                                    <Menu.Item
                                                        color="red"
                                                        leftSection={
                                                            <RiDeleteBinLine
                                                                size={14}
                                                                color="var(--mantine-color-red-6)"
                                                            />
                                                        }
                                                        onClick={handleDelete}
                                                    >
                                                        删除此版本
                                                    </Menu.Item>
                                                </Menu.Dropdown>
                                            </Menu>
                                        </Group>
                                    )}
                                </Group>
                            </Group>
                            {aiPair && (
                                <Box
                                    style={{
                                        border: '1px solid var(--mantine-color-default-border)',
                                        borderRadius: 'var(--mantine-radius-md)',
                                        padding: '8px 10px',
                                        backgroundColor: 'var(--mantine-color-default-hover)',
                                    }}
                                >
                                    <Group justify="space-between" align="center" gap={8} mb={4}>
                                        <Group gap={6} align="center">
                                            <RiSparklingLine size={14} />
                                            <Text size="xs" fw={500}>
                                                AI 差异说明（v{aiPair.from} → v{aiPair.to}）
                                            </Text>
                                        </Group>
                                        <Button
                                            size="xs"
                                            variant="light"
                                            leftSection={<RiSparklingLine size={14} />}
                                            loading={aiLoadingKey === pairKey}
                                            onClick={() => void handleAnalyzeAi(true)}
                                        >
                                            {currentAiSummary ? '重新分析' : 'AI 分析差异'}
                                        </Button>
                                    </Group>
                                    {aiLoadingKey === pairKey ? (
                                        <Text size="xs" c="dimmed">
                                            AI 正在分析两个版本的配置差异，请稍候…
                                        </Text>
                                    ) : currentAiSummary ? (
                                        <Text size="sm" style={{ whiteSpace: 'pre-wrap' }}>
                                            {currentAiSummary}
                                        </Text>
                                    ) : currentAiError ? (
                                        <Text size="xs" c="red">
                                            分析失败：{currentAiError}
                                        </Text>
                                    ) : (
                                        <Text size="xs" c="dimmed">
                                            点击「AI 分析差异」生成所选两个版本的差异说明
                                        </Text>
                                    )}
                                </Box>
                            )}
                            <Box
                                style={{
                                    flex: 1,
                                    minHeight: 0,
                                    border: '1px solid var(--mantine-color-default-border)',
                                    borderRadius: 'var(--mantine-radius-md)',
                                    overflow: 'hidden',
                                }}
                            >
                                {detailLoading ? (
                                    <Center h="100%">
                                        <Loader size="sm" />
                                    </Center>
                                ) : compareMode === 'previous' ? (
                                    !previousVersion ? (
                                        <Center h="100%">
                                            <Text size="sm" c="dimmed">
                                                当前为最早版本，无上一版本可对比
                                            </Text>
                                        </Center>
                                    ) : previousDetail ? (
                                        <DiffEditor
                                            height="100%"
                                            language="yaml"
                                            original={previousDetail.configuration || ''}
                                            modified={selected.configuration || ''}
                                            originalModelPath={`inmemory://scene-version/${sceneId}/v${previousDetail.versionNo}.yaml`}
                                            modifiedModelPath={`inmemory://scene-version/${sceneId}/v${selected.versionNo}.yaml`}
                                            keepCurrentOriginalModel
                                            keepCurrentModifiedModel
                                            theme={monacoTheme}
                                            options={{
                                                ...monacoOptions,
                                                originalEditable: false,
                                                readOnly: true,
                                                renderSideBySide: false,
                                            }}
                                        />
                                    ) : (
                                        <Center h="100%">
                                            <Loader size="sm" />
                                        </Center>
                                    )
                                ) : compareMode === 'latest' ? (
                                    !latestVersion ||
                                    selected.versionNo === latestVersion.versionNo ? (
                                        <Center h="100%">
                                            <Text size="sm" c="dimmed">
                                                当前版本即最新配置，无需对比
                                            </Text>
                                        </Center>
                                    ) : latestDetail ? (
                                        <DiffEditor
                                            height="100%"
                                            language="yaml"
                                            original={selected.configuration || ''}
                                            modified={latestDetail.configuration || ''}
                                            originalModelPath={`inmemory://scene-version/${sceneId}/v${selected.versionNo}.yaml`}
                                            modifiedModelPath={`inmemory://scene-version/${sceneId}/v${latestDetail.versionNo}.yaml`}
                                            keepCurrentOriginalModel
                                            keepCurrentModifiedModel
                                            theme={monacoTheme}
                                            options={{
                                                ...monacoOptions,
                                                originalEditable: false,
                                                readOnly: true,
                                                renderSideBySide: false,
                                            }}
                                        />
                                    ) : (
                                        <Center h="100%">
                                            <Loader size="sm" />
                                        </Center>
                                    )
                                ) : (
                                    <Editor
                                        height="100%"
                                        language="yaml"
                                        value={selected.configuration || ''}
                                        theme={monacoTheme}
                                        options={monacoOptions}
                                    />
                                )}
                            </Box>
                            {compareMode === 'previous' && previousDetail && previousVersion && (
                                <Text size="xs" c="dimmed">
                                    左侧为上一版本 v{previousVersion.versionNo}，右侧为所选版本 v
                                    {selected.versionNo}
                                </Text>
                            )}
                            {compareMode === 'latest' &&
                                latestDetail &&
                                latestVersion &&
                                selected.versionNo !== latestVersion.versionNo && (
                                    <Text size="xs" c="dimmed">
                                        左侧为所选版本 v{selected.versionNo}，右侧为当前版本 v
                                        {latestVersion.versionNo}
                                    </Text>
                                )}
                        </>
                    ) : (
                        <Center style={{ flex: 1 }}>
                            {detailLoading ? <Loader size="sm" /> : (
                                <Text size="xs" c="dimmed">
                                    请选择左侧历史版本查看详情
                                </Text>
                            )}
                        </Center>
                    )}
                </Box>
            </Box>
        </Stack>
    )
}
