const INVALID_FILENAME_CHARS = /[\\/:*?"<>|\r\n]/g

/**
 * 触发浏览器下载文本文件
 */
export function downloadTextFile(
    filename: string,
    content: string,
    mime = 'text/yaml;charset=utf-8',
) {
    const blob = new Blob([content], { type: mime })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    a.click()
    URL.revokeObjectURL(url)
    a.remove()
}

/**
 * 将场景名称转换为合法的文件名
 */
export function toSafeFilename(name: string, extension: string): string {
    const safeName = name.replace(INVALID_FILENAME_CHARS, '_').trim() || 'scene'
    return `${safeName}.${extension}`
}
