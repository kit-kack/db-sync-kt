import { notifications } from '@mantine/notifications'
import { RiFileCopyLine } from '@remixicon/react'
import { useState } from 'react'

export function useCopy() {
    const [copied, setCopied] = useState(false)

    function done() {
        setCopied(true)
        setTimeout(() => {
            setCopied(false)
        }, 2000)
    }

    function copy(text: string) {
        if (navigator.clipboard) {
            navigator.clipboard.writeText(text).then(() => {
                done()
                notifications.show({
                    title: '复制成功',
                    message: '已复制到剪贴板',
                    color: 'green',
                    icon: <RiFileCopyLine size={16} />,
                })
            })
            return
        }

        // 2.是否支持document.execCommand
        const textarea = document.createElement('textarea')
        textarea.style.opacity = '0'
        document.body.appendChild(textarea)
        textarea.value = text
        textarea.select()
        if (document.execCommand('copy')) {
            done()
            notifications.show({
                title: '复制成功',
                message: '已复制到剪贴板',
                color: 'green',
                icon: <RiFileCopyLine size={16} />,
            })
        } else {
            notifications.show({
                title: '复制失败',
                message: '当前环境不支持复制功能,请手动复制',
                color: 'red',
                icon: <RiFileCopyLine size={16} />,
            })
        }
        document.body.removeChild(textarea)
    }

    return { copied, copy }
}

export function doCopyAction(text: string): boolean {
    if (navigator.clipboard) {
        navigator.clipboard.writeText(text).then(() => {
            notifications.show({
                title: '复制成功',
                message: '已复制到剪贴板',
                color: 'green',
                icon: <RiFileCopyLine size={16} />,
            })
        })
        return true
    }

    // 2.是否支持document.execCommand
    const textarea = document.createElement('textarea')
    textarea.style.opacity = '0'
    document.body.appendChild(textarea)
    textarea.value = text
    textarea.select()
    const result = document.execCommand('copy')
    if (result) {
        notifications.show({
            title: '复制成功',
            message: '已复制到剪贴板',
            color: 'green',
            icon: <RiFileCopyLine size={16} />,
        })
    } else {
        notifications.show({
            title: '复制失败',
            message: '当前环境不支持复制功能,请手动复制',
            color: 'red',
            icon: <RiFileCopyLine size={16} />,
        })
    }
    document.body.removeChild(textarea)
    return result
}
