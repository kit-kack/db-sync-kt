import type { SceneInstance } from '@/store/scene'
import { ThemeIcon } from '@mantine/core'
import { RiGlobalLine, RiGroupLine, RiLockLine } from '@remixicon/react'

/**
 * 场景访问策略标记
 *
 * 侧边栏场景列表、访问权限胶囊与上拉菜单共用，保证同一策略在各处展示一致。
 */
export function ScenePolicyBadge({ policy }: Readonly<{ policy: SceneInstance['policy'] }>) {
    if (policy === 'public') {
        return (
            <ThemeIcon size="xs" variant="light" color="red">
                <RiGlobalLine size={10} color="var(--ti-color)" />
            </ThemeIcon>
        )
    }
    if (policy === 'auth') {
        return (
            <ThemeIcon size="xs" variant="light" color="orange">
                <RiGroupLine size={10} color="var(--ti-color)" />
            </ThemeIcon>
        )
    }
    return (
        <ThemeIcon size="xs" variant="light" color="green">
            <RiLockLine size={10} color="var(--ti-color)" />
        </ThemeIcon>
    )
}
