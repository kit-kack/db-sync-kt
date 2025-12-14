/**
 * 检查两个对象是否有差异
 */
export function isObjectHasDiff(obj1: Record<any, any>, obj2: Record<any, any>) {
    const keys1 = Object.keys(obj1)
    const keys2 = Object.keys(obj2)
    if (keys1.length !== keys2.length) {
        return true
    }
    for (const key of keys1) {
        if (obj1[key] !== obj2[key]) {
            return true
        }
    }
    return false
}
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
    if(timestamp === 0){
        return ' '
    }
    const diff = (Date.now() - timestamp) / 1000
    const days = Math.trunc(diff / 86400) // 天  24*60*60*1000
    if (days > 0) {
        const date = new Date(timestamp)
        const baseTimeStr = date.toLocaleTimeString()
        if (days > 10) {
            return new Date(timestamp).toLocaleDateString() + ' ' + baseTimeStr
        } else if (days === 1) {
            return '昨天' + baseTimeStr
        } else if (days === 2) {
            return '前天' + baseTimeStr
        } else {
            return days + '天前' + baseTimeStr
        }
    }
    const hours = Math.trunc(diff / 3600) - 24 * days // 小时 60*60 总小时数-过去的小时数=现在的小时数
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
