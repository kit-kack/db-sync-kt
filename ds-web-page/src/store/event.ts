import { nextTick, ref, type TemplateRef, toValue } from 'vue'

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

export interface UseEventLogOperationOptions {
    logContainerRef: TemplateRef<{
        scrollToBottom: () => void
    }>
}

export function useEventLogOperation({ logContainerRef }: UseEventLogOperationOptions) {
    const logList = ref<DbEventLog[]>([])
    let counter = 0
    function convertToLogMessage(event: DbEvent): string {
        switch (event.source) {
            case 'log':
            case 'error':
                return event.content
            case 'running':
                return '正在运行...'
            case 'sql-gen':
                let message = ''
                for (const item of event.result) {
                    message += `-- ${event.tableName} : ${item.sqlType.remark}\n${item.sql}`
                }
                return message
            case 'file':
                switch (event.type) {
                    case 'REFRESH':
                        return `已刷新文件LATEST标识`
                    case 'GENERATE_START':
                        return `开始生成文件 ${event.filename}`
                    default:
                        return `写入文件完成`
                }
            case 'sync':
                return `比较表${event.isDataOrElseStructure ? '数据' : '结构'}[${
                    event.residueCount
                }/${event.totalCount}${event.isStartOrElseEnd ? '开始' : '结束'}]: ${event.tableName}`
            case 'finish':
                return `执行完成`
            default:
                return `未知事件: ${event}`
        }
    }

    function appendEventToLog(event: DbEvent) {
        const prefix = `[${new Date(event.timestamp).toLocaleTimeString()}] `
        const message = convertToLogMessage(event)
        const group = Date.now() + '_' + counter++
        let logCount = 0
        const list = message.split('\n')
        for (const line of list) {
            logCount++
            logList.value.push({
                message: prefix + line,
                event,
                group: group,
            })
            if (event.source === 'sql-gen' && logCount > 10) {
                logList.value.push({
                    message: prefix + '后续' + (list.length - 10) + '行SQL不输出日志，避免页面卡顿',
                    event,
                    group: group,
                })
                break
            }
        }
        if (counter > 1000000) {
            counter = 0
        }
        // log-container滚动到最下面
        nextTick(() => {
            const logContainer = toValue(logContainerRef)
            if (logContainer) {
                logContainer.scrollToBottom()
            }
        })
    }

    return {
        logList,
        appendEventToLog,
    }
}
