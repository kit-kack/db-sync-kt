import { onMounted, onUnmounted } from 'vue'

export interface UseTimeInvokerOptions {
    callback: () => Promise<void>
    /**
     * 执行间隔，单位毫秒
     */
    interval: number
    /**
     * 初始是否立即执行
     */
    immediate?: boolean
}

export interface UseTimeInvokerReturn {
    /**
     * 结束执行
     */
    stop: () => void
    /**
     * 立即执行一次, 并继续loop
     */
    invokeNow: () => Promise<void>
}

/**
 * 使用定时器，且可手动立即触发执行
 */
export function useTimeInvoker(options: UseTimeInvokerOptions): UseTimeInvokerReturn {
    let timer: ReturnType<typeof setTimeout> | null = null

    /**
     * 结束执行
     */
    const stop = () => {
        if (timer) {
            clearTimeout(timer)
            timer = null
        }
    }

    /**
     * 循环执行
     */
    const invokeLoop = () => {
        timer = setTimeout(async () => {
            await options.callback()
            // 继续loop
            invokeLoop()
        }, options.interval)
    }

    /**
     * 立即执行一次, 并继续loop
     */
    const invokeNow = async () => {
        // 先结束loop执行
        stop()
        // 然后立即执行
        await options.callback()
        // 继续loop
        invokeLoop()
    }

    onMounted(() => {
        // eslint-disable-next-line @typescript-eslint/no-unused-expressions
        options.immediate ? invokeNow() : invokeLoop()
    })

    onUnmounted(() => {
        // 组件销毁时清除定时器
        stop()
    })

    return {
        stop,
        invokeNow,
    }
}
