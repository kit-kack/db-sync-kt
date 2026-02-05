import { Outlet, useNavigate } from 'react-router'
import Svg from '@assets/404.svg?react'
import { Button, Center, Stack, Title } from '@mantine/core'
import { getTokenSync } from '@/utils/init-axios'

export function RootLayout() {
    return <Outlet />
}

export function Page404() {
    const navigate = useNavigate()
    function navigateToValidPage() {
        if (getTokenSync()) {
            navigate('/dashboard')
        } else {
            navigate('/login')
        }
    }
    return (
        <Center h="100vh">
            <Stack align="center">
                <Svg width={400} height={300} />
                <Title order={2}>到不了的地方，不要到处打卡哦</Title>
                <Button onClick={navigateToValidPage}>返回首页</Button>
            </Stack>
        </Center>
    )
}
