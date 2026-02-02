import { $initScene, $nowConfiguration } from '@/store/scene'
import { $bannerUi } from '@/store/ui'
import {
    createFetchEventSourceInstance,
    type FetchEventSourceInstance,
} from '@/utils/fetch-event-source'
import { $axios, getTokenSync } from '@/utils/init-axios'
import { notifications } from '@mantine/notifications'
import { useFavicon } from 'ahooks'
import { useAtomValue, useSetAtom } from 'jotai'
import { useEffect, useRef, useState } from 'react'
import { useImmer } from 'use-immer'
import {
    Badge,
    Box,
    Center,
    Code,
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
} from '@remixicon/react'
import { formatDiffTime } from '@/utils/misc'
import { showModal } from '@/utils/showModal'
import DbSyncIcon from '@assets/database/db.svg?react'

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
} & Record<string, any>

export interface DbEventLog {
    message: string
    event: DbEvent
    group: string
}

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
    }
    start: number
    end: number
}

export function useDbSync(options: { refreshFileList: () => void }) {
    const [status, setStatus] = useState<DbSyncStatus | null>(null)
    const [statistics, updateStatistics] = useImmer<DbSyncStatistics>({
        data: { total: 0, now: 0, rate: 0 },
        structure: { total: 0, now: 0, rate: 0 },
        start: 0,
        end: 0,
    })
    const fetchEventSourceRef = useRef<FetchEventSourceInstance | null>(null)
    const errorMessage = useRef<string | null>(null)
    const configuration = useAtomValue($nowConfiguration)
    const scene = useAtomValue($initScene)
    const setBannerUi = useSetAtom($bannerUi)
    const [favicon, setFavicon] = useState<string>('db.svg')
    const changeFaviconTimer = useRef<ReturnType<typeof setInterval> | null>(null)

    useFavicon(favicon)

    function reset() {
        updateStatistics({
            data: { total: 0, now: 0, rate: 0 },
            structure: { total: 0, now: 0, rate: 0 },
            start: 0,
            end: 0,
        })
    }

    function handleClickStatus() {
        if (status === DbSyncStatus.ERROR) {
            showModal(() => ({
                title: (
                    <>
                        <Center>
                            <ThemeIcon variant="transparent" color="red">
                                <RiErrorWarningLine />
                            </ThemeIcon>
                            错误信息
                        </Center>
                    </>
                ),
                color: 'red',
                children: <Code>{errorMessage.current}</Code>,
            }))
        }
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
        console.log('statistics trigger', statistics)
        if (status !== null) {
            const totalElapsedTime = formatDiffTime(statistics.end - statistics.start)
            const dataProgress =
                statistics.data.total > 0
                    ? Math.round((statistics.data.now / statistics.data.total) * 100)
                    : 0
            const structureProgress =
                statistics.structure.total > 0
                    ? Math.round((statistics.structure.now / statistics.structure.total) * 100)
                    : 0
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
                            icon: <RiCheckLine size={14} />,
                            color: 'green',
                            text: '已完成',
                        }
                    case DbSyncStatus.ERROR:
                        return {
                            icon: <RiErrorWarningLine size={14} />,
                            color: 'red',
                            text: '同步失败',
                        }
                    case DbSyncStatus.TERMINATED:
                        return {
                            icon: <RiStopLine size={14} />,
                            color: 'orange',
                            text: '已终止',
                        }
                    default:
                        return {
                            icon: <RiPlayLine size={14} />,
                            color: 'gray',
                            text: '未知状态',
                        }
                }
            }

            const statusInfo = getStatusInfo()

            setBannerUi(() => (
                <Box p="md">
                    <Stack gap="sm">
                        {/* 标题和状态 */}
                        <Group justify="space-between" align="center">
                            <Group gap={1}>
                                <DbSyncIcon width={14} height={14} />
                                <Text fw={500} size="sm">
                                    数据库同步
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
                                            <RiDatabaseLine size={10} />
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
                                            <RiSettings3Line size={10} />
                                        </ThemeIcon>
                                        <Text size="xs" c="dimmed">
                                            结构同步
                                        </Text>
                                    </Group>
                                    <Text size="xs" c="dimmed">
                                        {statistics.structure.now}/{statistics.structure.total}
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

                        {/* 时间信息 */}
                        {statistics.start > 0 && (
                            <>
                                <Divider />
                                <Group justify="center" gap="xs">
                                    <ThemeIcon size="xs" variant="light" color="gray">
                                        <RiTimeLine size={10} />
                                    </ThemeIcon>
                                    <Text size="xs" c="dimmed">
                                        耗时: {totalElapsedTime}
                                    </Text>
                                </Group>
                            </>
                        )}
                    </Stack>
                </Box>
            ))
        } else {
            setBannerUi(null)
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
    }, [scene.id])

    function invokeEvent(event: DbEvent) {
        const isValidEvent = event && event.source && event.source.startsWith('dbsync-')
        if (!isValidEvent) {
            return
        }
        event.source = event.source.substring(7).trim()
        console.log('event', event, event.source)
        switch (event.source) {
            case 'running':
                if (status !== DbSyncStatus.RUNNING) {
                    setStatus(DbSyncStatus.RUNNING)
                    updateStatistics((draft) => {
                        draft.start = event.timestamp
                    })
                    // invokeNow()
                }
                break
            case 'sync':
                console.log('sync', event)
                updateStatistics((draft) => {
                    const target = (event as any).isDataOrElseStructure
                        ? draft.data
                        : draft.structure
                    target.total = (event as any).totalCount
                    target.now = (event as any).residueCount
                    target.rate = Math.trunc((target.now / target.total) * 100)
                })
                break
            case 'file':
                options.refreshFileList()
                // fileRefreshFlag.value = FileRefreshFlag.NEW
                break
            case 'finish':
                setStatus(DbSyncStatus.FINISH)
                break
            case 'error':
                setStatus(DbSyncStatus.ERROR)
                errorMessage.current = event.content
                notifications.show({
                    title: '数据库同步失败',
                    message: event.content,
                    color: 'red',
                })
                // $scene.value.status = DbSyncStatus.ERROR
                // invokeNow()
                break
        }
        updateStatistics((draft) => {
            draft.end = event.timestamp
        })
        // appendEventToLog(event)
    }

    async function startSync() {
        reset()
        const instance = createFetchEventSourceInstance()
        fetchEventSourceRef.current = instance

        try {
            await instance.fetch(`/api/dbsync`, {
                method: 'POST',
                headers: {
                    Authorization: getTokenSync() || '',
                },
                body: JSON.stringify({
                    configuration: configuration,
                    sceneId: scene.id,
                    sceneName: scene.name,
                }),
                onmessage: (event) => {
                    invokeEvent(event.data)
                },

                onerror: (error) => {},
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
                    sceneId: scene.id,
                },
            })
            .then(() => {
                notifications.show({
                    title: '数据库同步取消成功',
                    message: '数据库同步取消成功',
                    color: 'green',
                })
            })
    }

    return { status, statistics, startSync, stopSync }
}
