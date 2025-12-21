import { type MaybeRefOrGetter, ref, toValue, watchEffect } from 'vue'
import { $scene, type RuntimeConfiguration } from '@/store/scene'
import { type DbEvent, useEventLogOperation, type UseEventLogOperationOptions } from '@/store/event'
import {
    createFetchEventSourceInstance,
    type FetchEventSourceInstance,
} from '@/utils/fetch-event-source'
import { $axios } from '@/utils/init-axios'
import { MessagePlugin } from 'tdesign-vue-next'
import { useFavicon } from '@vueuse/core'
import { isEmpty } from 'lodash-es'

type UseDbSyncOperationOptions = UseEventLogOperationOptions & {
    emit: (event: 'run-trigger') => void
    configuration: MaybeRefOrGetter<string>
    runtimeSceneConfiguration: MaybeRefOrGetter<RuntimeConfiguration>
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
    const fileRefreshFlag = ref<FileRefreshFlag>(FileRefreshFlag.INIT)
    let fetchEventSource: FetchEventSourceInstance | null = null

    const favicon = useFavicon()
    let changeFaviconTimer: ReturnType<typeof setInterval> | null = null

    // const { invokeNow } = useTimeInvoker({
    //     immediate: true,
    //     interval: 5000,
    //     callback: async () => {
    //         const res = await $axios.get('/api/running', {
    //             params: {
    //                 scene: $scene.value.name,
    //             },
    //         })
    //         $scene.value.runningSessionKey = res.data as RunningSessionKey
    //     },
    // })

    watchEffect(() => {
        if (toValue($scene).status !== DbSyncStatus.RUNNING) {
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
                if (toValue($scene).status !== DbSyncStatus.RUNNING) {
                    $scene.value.status = DbSyncStatus.RUNNING
                    statistics.value.start = event.timestamp
                    // invokeNow()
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
                $scene.value.status = DbSyncStatus.FINISH
                // invokeNow()
                break
            case 'error':
                $scene.value.status = DbSyncStatus.ERROR
                // invokeNow()
                break
        }
        statistics.value.end = event.timestamp
        appendEventToLog(event)
    }

    function convertToRuntimeTableRuleList() {
        const config = toValue(options.runtimeSceneConfiguration)
        if (config && config.enabled) {
            const tableList = Object.keys(config.rules)
            const list: any[] = []
            for (const table of tableList) {
                const ruleConfig = config.rules[table]
                if (typeof ruleConfig !== 'object') {
                    continue
                }
                const ruleList = Object.keys(ruleConfig)
                for (const rule of ruleList) {
                    const config = ruleConfig[rule]
                    if (config?.enabled && !isEmpty(config.param)) {
                        list.push({
                            tableName: table,
                            ruleName: rule,
                            param: config.param,
                        })
                    }
                }
            }
            return list
        }
        return void 0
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
                    $scene.value.status = DbSyncStatus.ERROR
                    if (event.name === 'AbortError') {
                        $scene.value.status = DbSyncStatus.TERMINATED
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
                    sceneId: currentSceneInstance.id,
                    sceneName: currentSceneInstance.name,
                    runtimeTableRuleList: convertToRuntimeTableRuleList(),
                }),
            })
        } catch (e: unknown) {
            $scene.value.status = DbSyncStatus.ERROR
            MessagePlugin.error((e as Error).message)
            // invokeNow()
        }
    }

    function stopDbSync() {
        try {
            fetchEventSource?.abort()
            fetchEventSource = null
        } catch (ignored) {
            console.error(ignored)
        }

        if (toValue($scene).runningSessionKey?.type === 'self') {
            $axios
                .delete('/api/dbsync', {
                    params: {
                        sceneId: toValue($scene).id,
                    },
                })
                .then(() => {
                    options.emit('run-trigger')
                    MessagePlugin.success('终止成功')
                })
        }
    }

    return {
        statistics,
        fileRefreshFlag,
        startDbSync,
        stopDbSync,
        logList,
    }
}
