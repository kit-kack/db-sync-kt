import { useCacheableIco } from '@/hooks/useCacheableIco'
import { useState } from 'react'

export interface CacheableIcoProps {
    url: string
    size?: string
    children: React.ReactNode
}

export function CacheableIco({ url, size, children }: CacheableIcoProps) {
    const { resolvedSvgUrl, loaded } = useCacheableIco(url)
    const [error, setError] = useState(false)

    if (loaded && !error) {
        return <img width={size} src={resolvedSvgUrl} onError={() => setError(true)} />
    }

    // 未加载或加载失败，使用默认图标
    return <>{children}</>
}
