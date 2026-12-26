import {$statisticsUi, $theme} from '@/store/ui'
import {createFetchEventSourceInstance, type FetchEventSourceInstance,} from '@/utils/fetch-event-source'
import {$axios, getTokenSync, TOKEN_KEY} from '@/utils/init-axios'
import {notifications} from '@mantine/notifications'
import {useFavicon} from 'ahooks'
import {useAtomValue, useSetAtom} from 'jotai'
import {useEffect, useRef, useState} from 'react'
import {useImmer} from 'use-immer'
import {
    Badge,
    Box,
    Center,
    Divider,
    Group,
    Loader,
    Progress,
    RingProgress,
    Stack,
    Text,
    ThemeIcon,
} from '@mantine/core'
import {
    RiCheckLine,
    RiDatabaseLine,
    RiErrorWarningLine,
    RiPlayLine,
    RiSettings3Line,
    RiStopLine,
    RiTimeLine,
    RiTimelineView,
} from '@remixicon/react'
import {formatDiffTime} from '@/utils/misc'
import {showModal} from '@/utils/showModal'
import {Editor} from '@monaco-editor/react'
import {$nowDebouncedConfiguration, $nowRuntimeConf, $sceneId, $sceneMode, SceneMode} from '@/store/scene'
import {store} from "@/store";

export const enum DbSyncStatus {
    RUNNING = 1,
    FINISH = 2,
    ERROR = 3,
    TERMINATED = 4,
}

export type DbEvent = {
    /**
     * 事件类型
     */
    source: string
    /**
     * 事件类型
     */
    type?: string
    /**
     * 事件内容
     */
    content: string
    /**
     * 事件时间戳
     */
    timestamp: number
    /**
     * 任务开始时间（毫秒时间戳），由后端下发
     */
    startTime?: number
    /**
     * 任务结束时间（毫秒时间戳），由后端下发
     */
    endTime?: number
} & Record<string, any>



export interface DbSyncStatistics {
    data: {
        total: number
        now: number
        rate: number
    }
    structure: {
        total: number
        now: number
        rate: number
        /**
         * schema 对象（函数/存储过程/触发器/视图/序列）进度，与表进度分开累计，
         * 界面按“表数+对象数”展示
         */
        object: {
            total: number
            now: number
        }
    }
    /**
     * 任务开始时间（毫秒时间戳），由后端下发
     */
    start: number
    /**
     * 任务结束时间（毫秒时间戳），由后端下发
     */
    end: number
}

/**
 * 结构同步的整体进度：表与 schema 对象分别累计后合并计算
 */
function calcStructureRate(structure: DbSyncStatistics['structure']): number {
    const total = structure.total + structure.object.total
    const now = structure.now + structure.object.now
    return total > 0 ? Math.trunc((now / total) * 100) : 0
}

function convertToLogMessage(event: DbEvent): string {
    switch (event.source) {
        case 'log':
        case 'error':
            return event.content
        case 'sql-gen':
            return `-- ${event.tableName} : ${event.result.sqlType.remark}\n${event.result.sql}`
        case 'file':
            return `已刷新文件LATEST标识`
        case 'sync':
            return `比较表${event.isDataOrElseStructure ? '数据' : '结构'}[${
                event.residueCount
            }/${event.totalCount}${event.isStartOrElseEnd ? '开始' : '结束'}]: ${event.tableName}`
        case 'schema-object-sync':
            return `比较schema对象[${event.residueCount}/${event.totalCount}${
                event.isStartOrElseEnd ? '开始' : '结束'
            }]: ${event.kindName}`
        case 'finish':
            return `执行完成`
        case 'start-time':
            return `任务开始时间: ${new Date(event.startTime as number).toLocaleTimeString()}`
        case 'end-time':
            return `任务结束时间: ${new Date(event.endTime as number).toLocaleTimeString()}`
        default:
            return `未知事件: ${event}`
    }
}
export function useDbSync(options: { refreshFileList: () => void }) {
    const [status, setStatus] = useState<DbSyncStatus | null>(null)
    const [statistics, updateStatistics] = useImmer<DbSyncStatistics>({
        data: { total: 0, now: 0, rate: 0 },
        structure: { total: 0, now: 0, rate: 0, object: { total: 0, now: 0 } },
        start: 0,
        end: 0,
    })
    const fetchEventSourceRef = useRef<FetchEventSourceInstance | null>(null)
    const runtimeLog = useRef<string>('')
    const sceneId = useAtomValue($sceneId)
    const setStatisticsUi = useSetAtom($statisticsUi)
    const [favicon, setFavicon] = useState<string>('db.svg')
    const changeFaviconTimer = useRef<ReturnType<typeof setInterval> | null>(null)
    const theme = useAtomValue($theme)

    useFavicon(favicon)

    function reset() {
        updateStatistics({
            data: { total: 0, now: 0, rate: 0 },
            structure: { total: 0, now: 0, rate: 0, object: { total: 0, now: 0 } },
            start: 0,
            end: 0,
        })
        runtimeLog.current = ''
    }

    function handleClickStatus() {
        showModal(() => ({
            title: (
                <Group gap="xs">
                    <ThemeIcon variant="subtle">
                        <RiTimelineView color="var(--ti-color)" />
                    </ThemeIcon>
                    运行日志
                </Group>
            ),
            size: 'max(400px, 50vw)',
            color: 'red',
            children: (
                <Editor
                    options={{ readOnly: true }}
                    theme={theme === 'dark' ? 'vs-dark' : 'light'}
                    value={runtimeLog.current || ''}
                    language="text"
                    height="max(400px, 30vh)"
                    width="100%"
                />
            ),
        }))
    }

    useEffect(() => {
        if (status === DbSyncStatus.RUNNING) {
            if (!changeFaviconTimer.current) {
                changeFaviconTimer.current = setInterval(() => {
                    setFavicon(favicon === 'db-active.svg' ? 'db.svg' : 'db-active.svg')
                }, 500)
            }
        } else {
            setFavicon('db.svg')
            if (changeFaviconTimer.current) {
                clearInterval(changeFaviconTimer.current)
                changeFaviconTimer.current = null
            }
        }
        if (status !== null) {
            const totalElapsedTime = formatDiffTime(statistics.end - statistics.start)
            const dataProgress = statistics.data.rate
            const structureProgress = statistics.structure.rate
            const overallProgress = Math.round((dataProgress + structureProgress) / 2)

            // 获取状态信息
            const getStatusInfo = () => {
                switch (status) {
                    case DbSyncStatus.RUNNING:
                        return {
                            icon: <Loader color="blue" size={14} />,
                            color: 'blue',
                            text: '同步中',
                        }
                    case DbSyncStatus.FINISH:
                        return {
                            icon: <RiCheckLine size={14} color="var(--badge-color)" />,
                            color: 'green',
                            text: '已完成',
                        }
                    case DbSyncStatus.ERROR:
                        return {
                            icon: <RiErrorWarningLine size={14} color="var(--badge-color)" />,
                            color: 'red',
                            text: '同步失败',
                        }
                    case DbSyncStatus.TERMINATED:
                        return {
                            icon: <RiStopLine size={14} color="var(--badge-color)" />,
                            color: 'orange',
                            text: '已终止',
                        }
                    default:
                        return {
                            icon: <RiPlayLine size={14} color="var(--badge-color)" />,
                            color: 'gray',
                            text: '未知状态',
                        }
                }
            }

            const statusInfo = getStatusInfo()

            setStatisticsUi(() => (
                <Box p="md">
                    <Stack gap="sm">
                        {/* 标题和状态 */}
                        <Group justify="space-between" align="center">
                            <Group justify="center" gap="xs">
                                <ThemeIcon size="xs" variant="light" color="gray">
                                    <RiTimeLine size={10} color="var(--ti-color)" />
                                </ThemeIcon>
                                <Text size="xs" c="dimmed">
                                    耗时: {totalElapsedTime}
                                </Text>
                            </Group>
                            <Badge
                                size="sm"
                                variant="light"
                                color={statusInfo.color}
                                leftSection={statusInfo.icon}
                                onClick={handleClickStatus}
                            >
                                {statusInfo.text}
                            </Badge>
                        </Group>

                        <Divider />

                        {/* 总体进度环形图 */}
                        <Center>
                            <RingProgress
                                size={80}
                                thickness={8}
                                sections={[{ value: overallProgress, color: statusInfo.color }]}
                                label={
                                    <Center>
                                        <Text size="xs" fw={700}>
                                            {overallProgress}%
                                        </Text>
                                    </Center>
                                }
                            />
                        </Center>

                        {/* 详细进度 */}
                        <Stack gap="xs">
                            {/* 数据同步进度 */}
                            <Box>
                                <Group justify="space-between" mb={4}>
                                    <Group gap="xs">
                                        <ThemeIcon size="xs" variant="light" color="green">
                                            <RiDatabaseLine size={10} color="var(--ti-color)" />
                                        </ThemeIcon>
                                        <Text size="xs" c="dimmed">
                                            数据同步
                                        </Text>
                                    </Group>
                                    <Text size="xs" c="dimmed">
                                        {statistics.data.now}/{statistics.data.total}
                                    </Text>
                                </Group>
                                <Progress
                                    color="green"
                                    radius="sm"
                                    size="sm"
                                    value={dataProgress}
                                    striped={status === DbSyncStatus.RUNNING}
                                    animated={status === DbSyncStatus.RUNNING}
                                />
                            </Box>

                            {/* 结构同步进度 */}
                            <Box>
                                <Group justify="space-between" mb={4}>
                                    <Group gap="xs">
                                        <ThemeIcon size="xs" variant="light" color="blue">
                                            <RiSettings3Line size={10} color="var(--ti-color)" />
                                        </ThemeIcon>
                                        <Text size="xs" c="dimmed">
                                            结构同步
                                        </Text>
                                    </Group>
                                    <Text size="xs" c="dimmed">
                                        {statistics.structure.object.total > 0
                                            ? `${statistics.structure.now}+${statistics.structure.object.now}/${statistics.structure.total}+${statistics.structure.object.total}`
                                            : `${statistics.structure.now}/${statistics.structure.total}`}
                                    </Text>
                                </Group>
                                <Progress
                                    color="blue"
                                    radius="sm"
                                    size="sm"
                                    value={structureProgress}
                                    striped={status === DbSyncStatus.RUNNING}
                                    animated={status === DbSyncStatus.RUNNING}
                                />
                            </Box>
                        </Stack>
                    </Stack>
                </Box>
            ))
        } else {
            setStatisticsUi(null)
        }
    }, [statistics, status])

    // 切换scene时需要reset

    useEffect(() => {
        setStatus(null)
        setFavicon('db.svg')
        if (changeFaviconTimer.current) {
            clearInterval(changeFaviconTimer.current)
            changeFaviconTimer.current = null
        }
        reset()
        fetchEventSourceRef.current = null
    }, [sceneId])

    function invokeEvent(event: DbEvent) {
        const isValidEvent = event && event.source && event.source.startsWith('dbsync-')
        if (!isValidEvent) {
            return
        }
        event.source = event.source.substring(7).trim()
        switch (event.source) {
            case 'start-time':
                if (status !== DbSyncStatus.RUNNING) {
                    setStatus(DbSyncStatus.RUNNING)
                }
                updateStatistics((draft) => {
                    draft.start = (event as any).startTime
                })
                break
            case 'end-time':
                updateStatistics((draft) => {
                    draft.end = (event as any).endTime
                })
                break
            case 'sync':
                updateStatistics((draft) => {
                    const target = (event as any).isDataOrElseStructure
                        ? draft.data
                        : draft.structure
                    target.total = (event as any).totalCount
                    target.now = (event as any).residueCount
                    if (target === draft.structure) {
                        target.rate = calcStructureRate(draft.structure)
                    } else {
                        target.rate = Math.trunc((target.now / target.total) * 100)
                    }
                })
                break
            case 'schema-object-sync':
                // schema 对象对比进度：与表进度分开累计，界面合并展示
                updateStatistics((draft) => {
                    draft.structure.object.total = (event as any).totalCount
                    draft.structure.object.now = (event as any).residueCount
                    draft.structure.rate = calcStructureRate(draft.structure)
                })
                break
            case 'file':
                options.refreshFileList()
                // fileRefreshFlag.value = FileRefreshFlag.NEW
                break
            case 'finish':
                setStatus(DbSyncStatus.FINISH)
                updateStatistics((draft) => {
                    draft.data.now = draft.data.total
                    draft.data.rate = 100
                    draft.structure.now = draft.structure.total
                    draft.structure.object.now = draft.structure.object.total
                    draft.structure.rate = 100
                })
                // 差异报告在同步成功后才写入，完成时刷新一次文件列表
                options.refreshFileList()
                break
            case 'error':
                setStatus(DbSyncStatus.ERROR)
                runtimeLog.current += event.stackTrace || event.content
                notifications.show({
                    title: '数据库同步失败',
                    message: event.content,
                    color: 'red',
                })
                break
        }
        // 最终耗时以任务结束事件下发的结束时间为准；
        // file 是单例事件，timestamp 是类加载时间，不能用来更新实时结束时间
        if (
            event.source !== 'finish' &&
            event.source !== 'error' &&
            event.source !== 'end-time' &&
            event.source !== 'file'
        ) {
            updateStatistics((draft) => {
                draft.end = event.timestamp
            })
        }
        // 追加日志
        const prefix = `[${new Date(event.timestamp).toLocaleTimeString()}] `
        const message = convertToLogMessage(event)
        runtimeLog.current += prefix + message + '\n'
        // appendEventToLog(event)
    }

    async function startSync() {
        reset()
        const instance = createFetchEventSourceInstance()
        fetchEventSourceRef.current = instance

        const sceneMode = store.get($sceneMode);
        const body = sceneMode == SceneMode.CODE ? {
            configuration: store.get($nowDebouncedConfiguration)
        }: {
            tableConf: store.get($nowRuntimeConf)
        }

        try {
            await instance.fetch(`/api/dbsync`, {
                method: 'POST',
                headers: {
                    [TOKEN_KEY]: getTokenSync() || '',
                },
                body: JSON.stringify({
                    ...body,
                    sceneId: sceneId,
                }),
                onmessage: (event) => {
                    invokeEvent(event.data)
                },

                onerror: () => {},
            })
        } catch (e) {
            setStatus(DbSyncStatus.ERROR)
            notifications.show({
                title: '数据库同步失败',
                message: (e as Error).message,
                color: 'red',
            })
        }
    }

    async function stopSync() {
        try {
            fetchEventSourceRef.current?.abort()
            fetchEventSourceRef.current = null
        } catch (e) {
            console.error(e)
        }
        setStatus(DbSyncStatus.TERMINATED)

        $axios
            .delete(`/api/dbsync`, {
                params: {
                    sceneId: sceneId,
                },
            })
            .then(() => {
                notifications.show({
                    message: '数据库同步已终止',
                })
            })
    }

    return { status, startSync, stopSync }
}
