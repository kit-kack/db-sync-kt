import { Avatar, type AvatarProps } from '@mantine/core'
import { useEffect, useState } from 'react'

type UserAvatarProps = Omit<AvatarProps, 'src'> & {
    /** 用户头像地址：前端直接请求，为空或加载失败时展示默认头像 */
    avatarUrl?: string | null
}

export function UserAvatar({ avatarUrl, imageProps, ...rest }: UserAvatarProps) {
    const url = avatarUrl?.trim() || null
    const [failed, setFailed] = useState(false)

    // 地址变化时重置失败状态，避免沿用上一个头像的加载结果
    useEffect(() => setFailed(false), [url])

    return (
        <Avatar
            {...rest}
            src={failed ? null : url}
            imageProps={{
                ...imageProps,
                onError: (event) => {
                    imageProps?.onError?.(event)
                    setFailed(true)
                },
            }}
        />
    )
}
