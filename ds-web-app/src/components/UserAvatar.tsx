import { APP_URL } from '@/utils/init-axios'
import { Avatar, type AvatarProps } from '@mantine/core'

type UserAvatarProps = AvatarProps & {
    avatarId?: string
}

export function UserAvatar(props: UserAvatarProps) {
    return (
        <Avatar
            {...props}
            src={props.avatarId ? `${APP_URL}/api/resource/preview/${props.avatarId}` : null}
        />
    )
}
