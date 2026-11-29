import type { SceneInstance } from '@/store/scene'
import { ThemeIcon } from '@mantine/core'
import { RiGlobalLine, RiGroupLine, RiLockLine, RiSparkling2Fill } from '@remixicon/react'

/**
 * 场景访问策略标记
 *
 * 侧边栏场景列表、访问权限胶囊与上拉菜单共用，保证同一策略在各处展示一致。
 */
export function ScenePolicyBadge({
    policy,
    isNew,
}: Readonly<{ policy: SceneInstance['policy']; isNew?: boolean }>) {
    if (isNew) {
        return (
            <ThemeIcon
                size="xs"
                color="red"
                variant="gradient"
                gradient={{ from: '#20E2D79A', to: '#F9FEA5', deg: 120 }}
            >
                <RiSparkling2Fill size={10} color="var(--ti-color)" />
            </ThemeIcon>
        )
    }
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
