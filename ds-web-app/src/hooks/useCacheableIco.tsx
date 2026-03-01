import { useMount } from 'ahooks'
import { useState } from 'react'

function getHostname(url: string) {
    try {
        return new URL(url).hostname
        // eslint-disable-next-line @typescript-eslint/no-unused-vars
    } catch (_) {
        return null
    }
}

const ICO_API = 'https://api.xinac.net/icon/?url=%u'

export function useCacheableIco(url: string) {
    const [resolvedSvgUrl, setResolvedSvgUrl] = useState<string>('')
    const [loaded, setLoaded] = useState<boolean>(false)

    useMount(async () => {
        const hostname = getHostname(url)
        if (!hostname) {
            return
        }

        // 先使用本地缓存
        const cacheIcoUrl = localStorage.getItem(`ico-${hostname}`)
        if (cacheIcoUrl) {
            setResolvedSvgUrl(cacheIcoUrl)
            setLoaded(true)
        }
        const finalIcoUrl = ICO_API.replace('%u', hostname)

        // 远程请求
        const img = new Image()
        img.src = finalIcoUrl
        img.crossOrigin = '*'
        img.onload = () => {
            try {
                const canvas = document.createElement('canvas')
                canvas.width = img.width
                canvas.height = img.height
                const ctx = canvas.getContext('2d')
                // eslint-disable-next-line @typescript-eslint/no-unused-expressions
                ctx && ctx.drawImage(img, 0, 0)
                const base64 = canvas.toDataURL()
                // 存入缓存
                localStorage.setItem(`ico-${hostname}`, base64)
                setResolvedSvgUrl(base64)
                setLoaded(true)
            } catch (ex) {
                console.error(ex)
                setLoaded(false)
            }
        }
    })

    return { resolvedSvgUrl, loaded }
}
