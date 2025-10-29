import {type MaybeRefOrGetter, ref, toValue, watchEffect} from 'vue'
import { $scene, type RunningSessionKey } from '@/store/scene'
import { type DbEvent, useEventLogOperation, type UseEventLogOperationOptions } from '@/store/event'
import {
    createFetchEventSourceInstance,
    type FetchEventSourceInstance,
} from '@/utils/fetch-event-source'
import { $axios } from '@/utils/init-axios'
import { MessagePlugin } from 'tdesign-vue-next'
import { useFavicon } from '@vueuse/core'
import { useTimeInvoker } from '@/hooks/useTimeInvoker.ts'

type UseDbSyncOperationOptions = UseEventLogOperationOptions & {
    emit: (event: 'run-trigger') => void
    configuration: MaybeRefOrGetter<string>
}

interface DbSyncStatistics {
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

export const enum DbSyncStatus {
    RUNNING = 1,
    FINISH = 2,
    ERROR = 3,
    TERMINATED = 4,
}

export const enum FileRefreshFlag {
    INIT = 1,
    NEW = 2,
    LOADED = 3,
}

export function useDbSyncOperation(options: UseDbSyncOperationOptions) {
    const { logList, appendEventToLog } = useEventLogOperation(options)
    const currentSceneRunningKey = ref<RunningSessionKey>({})
    const statistics = ref<DbSyncStatistics>({
        data: {
            total: 0,
            now: 0,
            rate: 0,
        },
        structure: {
            total: 0,
            now: 0,
            rate: 0,
        },
        start: 0,
        end: 0,
    })
    const status = ref<DbSyncStatus | null>(null)
    const fileRefreshFlag = ref<FileRefreshFlag>(FileRefreshFlag.INIT)
    let fetchEventSource: FetchEventSourceInstance | null = null

    const favicon = useFavicon()
    let changeFaviconTimer: ReturnType<typeof setInterval> | null = null

    const { invokeNow } = useTimeInvoker({
        immediate: true,
        interval: 5000,
        callback: async () => {
            const res = await $axios.get('/api/running', {
                params: {
                    scene: $scene.value.name,
                },
            })
            currentSceneRunningKey.value = res.data as RunningSessionKey
        },
    })

    watchEffect(() => {
        if (status.value !== DbSyncStatus.RUNNING) {
            if (changeFaviconTimer != null) {
                clearInterval(changeFaviconTimer)
                changeFaviconTimer = null
                if (favicon.value?.includes('active')) {
                    favicon.value = 'db.svg'
                }
            }
        } else if (changeFaviconTimer === null) {
            changeFaviconTimer = setInterval(() => {
                favicon.value = favicon.value?.includes('active') ? 'db.svg' : 'db-active.svg'
            }, 500)
        }
    })

    function resetStatistics() {
        statistics.value = {
            data: {
                total: 0,
                now: 0,
                rate: 0,
            },
            structure: {
                total: 0,
                now: 0,
                rate: 0,
            },
            start: 0,
            end: 0,
        }

        logList.value = []
    }

    function invokeEvent(event: DbEvent) {
        const isValidEvent = event && event.source && event.source.startsWith('dbsync-')
        if (!isValidEvent) {
            return
        }
        event.source = event.source.substring(7).trim()
        switch (event.source) {
            case 'running':
                if (status.value !== DbSyncStatus.RUNNING) {
                    status.value = DbSyncStatus.RUNNING
                    statistics.value.start = event.timestamp
                    invokeNow()
                }
                break
            case 'sync':
                const target = (event as any).isDataOrElseStructure
                    ? statistics.value.data
                    : statistics.value.structure
                target.total = (event as any).totalCount
                target.now = (event as any).residueCount
                target.rate = Math.trunc((target.now / target.total) * 100)
                break
            case 'file':
                fileRefreshFlag.value = FileRefreshFlag.NEW
                break
            case 'finish':
                status.value = DbSyncStatus.FINISH
                invokeNow()
                break
        }
        statistics.value.end = event.timestamp
        appendEventToLog(event)
    }

    async function startDbSync() {
        options.emit('run-trigger')
        resetStatistics()
        const currentSceneInstance = toValue($scene)
        try {
            fetchEventSource = createFetchEventSourceInstance()
            await fetchEventSource.fetch(`/api/dbsync`, {
                onmessage(event) {
                    invokeEvent(event.data)
                },
                onerror(event) {
                    status.value = DbSyncStatus.ERROR
                    if (event.name === 'AbortError') {
                      status.value = DbSyncStatus.TERMINATED
                        const now = new Date()
                        logList.value.push({
                            message: `[${now.toLocaleTimeString()}] 用户主动终止请求`,
                            group: now.getTime() + '-error',
                            event: {
                                ...event,
                                source: 'error',
                            },
                        })
                    } else {
                        MessagePlugin.error(event.message)
                    }
                },
                method: 'POST',
                body: JSON.stringify({
                    configuration: toValue(options.configuration),
                    name: currentSceneInstance.name,
                }),
            })
        } catch (e: unknown) {
            status.value = DbSyncStatus.ERROR
            MessagePlugin.error((e as Error).message)
            invokeNow()
        }
    }

    function stopDbSync() {
        try {
            fetchEventSource?.abort()
            fetchEventSource = null
        } catch (ignored) {}

        if (toValue(currentSceneRunningKey)?.type === 'self') {
            $axios
                .delete('/api/dbsync', {
                    params: {
                        scene: toValue($scene).name,
                    },
                })
                .then(() => {
                    options.emit('run-trigger')
                    MessagePlugin.success('终止成功')
                })
        }
    }

    return {
        status,
        statistics,
        fileRefreshFlag,
        startDbSync,
        stopDbSync,
        logList,
        currentSceneRunningKey,
    }
}
