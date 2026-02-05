import { Center, Stack, Title } from '@mantine/core'

import SvgLight from './light.svg?react'
import SvgDark from './dark.svg?react'
import { useAtomValue } from 'jotai'
import { $theme } from '@/store/ui'

export function HomePage() {
    const theme = useAtomValue($theme)

    return (
        <Center h="calc(100vh -  calc(var(--app-shell-header-offset, 0rem) + var(--app-shell-padding)) - calc(var(--app-shell-header-offset, 0rem) + var(--app-shell-padding)) )">
            <Stack align="center" className="backdrop-blur-[1px]">
                {theme === 'light' ? (
                    <>
                        <SvgLight width={400} height={300} />
                    </>
                ) : (
                    <>
                        <SvgDark width={400} height={300} />
                    </>
                )}
                <Title order={3}>欢迎使用数据库同步工具</Title>
            </Stack>
        </Center>
    )
}
