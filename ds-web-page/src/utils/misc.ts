/**
 * 格式化文件大小
 */
export function formatFileSize(size: number) {
    if (size < 1024) {
        return size + 'B'
    } else if (size < 1024 * 1024) {
        return (size / 1024).toFixed(2) + 'KB'
    } else if (size < 1024 * 1024 * 1024) {
        return (size / 1024 / 1024).toFixed(2) + 'MB'
    }
}

/**
 * 格式化时间
 */
export function formatTime(timestamp: number) {
    if (timestamp === 0) {
        return ' '
    }
    const now = new Date()
    const date = new Date(timestamp)
    // 判断是否为同一天
    const isSameDay =
        now.getFullYear() === date.getFullYear() &&
        now.getMonth() === date.getMonth() &&
        now.getDate() === date.getDate()
    const diff = (now.getTime() - timestamp) / 1000
    if (isSameDay) {
        const hours = Math.trunc(diff / 3600) // 小时 60*60 总小时数-过去的小时数=现在的小时数
        if (hours > 0) {
            return hours + '小时前'
        }
        const minutes = Math.trunc((diff % 3600) / 60) // 分钟 -(day*24) 以60秒为一整份 取余 剩下秒数 秒数/60 就是分钟数
        if (minutes > 0) {
            return minutes + '分钟前'
        }
        const seconds = Math.trunc(diff % 60) // 以60秒为一整份 取余 剩下秒数

        if (seconds > 0) {
            return seconds + '秒前'
        }
        return '现在'
    }
    const baseTimeStr = date.toLocaleTimeString()
    // 相差天数
    const days = Math.trunc(diff / 86400)
    if (days > 10) {
        return date.toLocaleDateString() + ' ' + baseTimeStr
    } else if (days === 1) {
        return '昨天' + baseTimeStr
    } else if (days === 2) {
        return '前天' + baseTimeStr
    } else {
        return days + '天前' + baseTimeStr
    }
}
/**
 * 格式化时间
 */
export function formatDiffTime(diffTime: number) {
    const seconds = Math.trunc(diffTime / 1000)
    if (seconds <= 0) {
        return diffTime + 'ms'
    }
    const minutes = Math.trunc(seconds / 60)
    if (minutes <= 0) {
        const ms = diffTime % 1000
        return seconds + '.' + ms + 's'
    }
    const s = minutes % 60
    return minutes + '.' + s + 'm'
}
