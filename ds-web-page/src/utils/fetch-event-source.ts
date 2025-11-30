type FetchEventSourceOptions = RequestInit & {
    onopen?: (response: Response) => Promise<void> | void
    onmessage: (message: any) => Promise<void> | void
    onerror?: (error: any) => Promise<void> | void
    done?: (response: Response) => Promise<void> | void
}

export interface FetchEventSourceInstance {
    fetch(url: string, options: FetchEventSourceOptions): Promise<void>
    /**
     * 取消请求
     */
    abort(): void
}

/**
 * 创建一个 FetchEventSource 实例
 */
export function createFetchEventSourceInstance(): FetchEventSourceInstance {
    const controller = new AbortController()
    let internalBuffer: string | undefined = undefined

    /**
     * SSE 文本解析
     * @param {string} chunk - decode 后的 SSE 格式数据块
     * @param {Function} callback
     * @param parseJson
     */
    function eventsourceParser(chunk: string, callback: Function, parseJson: boolean = true) {
        let message: Record<string, any> = {}
        const buffer = (internalBuffer || '') + chunk
        const lines = buffer.split('\n')
        const onMessage = (message: object) => callback?.(message)

        // SSE 规范要求每个事件使用空行即 \n\n 进行分割
        // 移除最后一行，若事件完整则为空行，若事件不完整则留作下次处理
        internalBuffer = lines.pop()

        // 若数据为空则直接返回
        if (lines.length === 0) {
            return onMessage(message)
        }

        // 解析原始数据
        lines.forEach((item) => {
            // 空行表示一个完整事件的结束
            if (item.trim() === '') {
                // 是否自动解析 JSON
                if (parseJson) {
                    try {
                        message.data = JSON.parse(message.data)
                    } catch (e) {}
                }
                onMessage(message) // 返回数据
                message = {} // 重置事件返回的数据
            } else {
                const fieldLength = item.indexOf(':')
                const field = item.substring(0, fieldLength).trim()
                const value = item.substring(fieldLength + 1).trim()

                // 处理数据
                if (field) {
                    switch (field) {
                        case 'data':
                            message.data = value
                            break
                        default: // id, event, retry
                            message[field] = /^\d+$/.test(value) ? parseInt(value) : value
                    }
                }
            }
        })
    }

    const abort = () => controller.abort()

    return {
        abort,
        async fetch(url: string, options: FetchEventSourceOptions) {
            // 覆盖默认headers
            options.headers = {
                'Content-Type': 'application/json',
                Accept: 'text/event-stream',
                ...options.headers,
            }

            try {
                const response = await fetch(url, {
                    signal: controller.signal,
                    ...options,
                })

                await options.onopen?.(response)

                // 响应异常
                if (!response.ok) {
                    const contentType = response.headers.get('content-type')
                    // @ts-ignore
                    const ACCEPT = options.headers['Accept']
                    if (!String(contentType).startsWith(ACCEPT)) {
                        console.error(
                            `Expected content-type to be ${ACCEPT}, Actual: ${contentType}`,
                        )
                    }
                    throw new Error(`HTTP ${response.status}`)
                }

                // 读取流
                const reader = response.body!!.getReader()
                const decoder = new TextDecoder()
                async function readStream() {
                    const { done, value } = await reader.read()

                    // DONE
                    if (done) return options.done?.(response)

                    const chunk = decoder.decode(value) // 解码 Uint8Array
                    eventsourceParser(chunk, options.onmessage) // 解析 SSE 数据格式

                    await readStream()
                }
                await readStream()
            } catch (error) {
                abort()
                internalBuffer = undefined
                options.onerror?.(error)
            }
        },
    }
}
