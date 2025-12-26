import { onMounted, ref } from 'vue'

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
    const resolvedSvgUrl = ref<string>('')
    const loaded = ref<boolean>(false)

    onMounted(() => {
        const hostname = getHostname(url)
        if (!hostname) {
            return
        }
        const cacheIcoUrl = localStorage.getItem(`ico-${hostname}`)
        if (cacheIcoUrl) {
            resolvedSvgUrl.value = cacheIcoUrl
            loaded.value = true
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
                resolvedSvgUrl.value = base64
                loaded.value = true
            } catch (ex) {
                console.error(ex)
                loaded.value = false
            }
        }
    })

    return {
        resolvedSvgUrl,
        loaded,
    }
}
