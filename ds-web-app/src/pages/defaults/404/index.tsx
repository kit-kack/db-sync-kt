import { Button, Center, Stack, Title } from '@mantine/core'
import { getTokenSync } from '@/utils/init-axios'
import { useNavigate, useRouteError } from 'react-router'

import SvgLight from './light.svg?react'
import SvgDark from './dark.svg?react'
import { useAtomValue } from 'jotai'
import { $theme } from '@/store/ui'
import { toString } from 'lodash-es'

export function ErrorPage404() {
    const theme = useAtomValue($theme)
    const navigate = useNavigate()

    const error = useRouteError() as any

    const errorMessage =
        error.internal && error.status === 404
            ? ''
            : toString(error.statusText || error.messsage || error.data || error)

    console.error(error)

    function navigateToValidPage() {
        if (getTokenSync()) {
            navigate('/dashboard')
        } else {
            navigate('/login')
        }
    }
    return (
        <Center h="100vh">
            <Stack align="center" className="backdrop-blur-[1px]">
                {theme === 'light' ? (
                    <>
                        <SvgLight width={400} height={300} />
                        <Title order={2} unselectable="on">
                            你寻的那一页，或许正在风中翻向你
                        </Title>
                    </>
                ) : (
                    <>
                        <SvgDark width={400} height={300} />
                        <Title order={2} unselectable="on">
                            世界在此处留白，等你用脚步填满
                        </Title>
                    </>
                )}
                <Button onClick={navigateToValidPage}>返回首页</Button>
                <pre className="text-[12px] text-[#b84242]">
                    <code>{errorMessage}</code>
                </pre>
            </Stack>
        </Center>
    )
}
