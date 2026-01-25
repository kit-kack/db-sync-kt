import { getLoginPlatform, login } from '@/api/login'
import { store } from '@/store'
import {
    Button,
    Center,
    Divider,
    Paper,
    PasswordInput,
    Stack,
    TextInput,
    Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { RiGiteeFill, RiGithubFill, RiGitlabFill } from '@remixicon/react'
import { type ActionFunctionArgs, Form, replace, useLoaderData, useNavigate } from 'react-router'
import { toString } from 'lodash-es'
import { setToken } from '@/utils/init-axios'
import { useEventListener } from 'ahooks'
import { $user } from '@/store/user'

export async function loginLoader() {
    const loginPlatform = await getLoginPlatform()
    return { loginPlatform }
}

export async function loginAction({ request }: ActionFunctionArgs) {
    const formData = await request.formData()
    const username = formData.get('username') as string
    const password = formData.get('password') as string

    try {
        const result = await login({ username, password })
        if (result) {
            setToken(result.accessToken)
            store.set($user, result.user)
            notifications.show({
                title: '登录成功',
                message: '欢迎进入数据库同步平台',
            })
            return replace('/dashboard')
        }
    } catch (error) {
        notifications.show({
            color: 'red',
            title: '登录失败',
            message: toString(error),
        })
    }
}

export function LoginPage() {
    const { loginPlatform } = useLoaderData<GetLoaderData<typeof loginLoader>>()
    const navigate = useNavigate()

    const handleOAuthLogin = () => {
        window.open('http://localhost:8080/api/oauth', '_oauth', 'popup=true,width=800,height=600')
    }

    useEventListener('message', (event) => {
        const data = event.data || {}
        if (data.type === 'dbsync-oauth-success' && data.token) {
            console.log('OAuth 登录成功', data)
            setToken(data.token)
            store.set($user, data.user)
            notifications.show({
                title: '认证登录成功',
                message: '欢迎进入数据库同步平台',
            })
            navigate('/dashboard', {
                replace: true,
            })
        }
    })

    return (
        <Center h="100vh">
            <Paper shadow="md" p="xl" radius="md" w={400}>
                <Stack gap="md">
                    <Title order={3} ta="center" mb="md">
                        数据库同步平台
                    </Title>

                    <Form method="post">
                        <Stack gap="md">
                            <TextInput
                                label="用户名"
                                placeholder="请输入用户名"
                                name="username"
                                required
                            />

                            <PasswordInput
                                label="密码"
                                placeholder="请输入密码"
                                name="password"
                                required
                            />

                            <Button type="submit" fullWidth size="md" mt="md">
                                登录
                            </Button>
                        </Stack>
                    </Form>

                    {loginPlatform && (
                        <>
                            <Divider label="或者" labelPosition="center" my="md" />

                            {(() => {
                                const platformConfig = getGitPlatformConfig(loginPlatform.name)
                                return (
                                    <Button
                                        variant="subtle"
                                        fullWidth
                                        size="md"
                                        onClick={handleOAuthLogin}
                                        leftSection={platformConfig.icon}
                                    >
                                        使用 {platformConfig.displayName} 登录
                                    </Button>
                                )
                            })()}
                        </>
                    )}
                </Stack>
            </Paper>
        </Center>
    )
}

export function getGitPlatformConfig(platformName: string, size: number = 20) {
    switch (platformName.toLowerCase()) {
        case 'github':
            return {
                icon: <RiGithubFill size={size} color="#24292e" />,
                displayName: 'GitHub',
            }
        case 'gitlab':
            return {
                icon: <RiGitlabFill size={size} color="#fc6d26" />,
                displayName: 'GitLab',
            }
        case 'gitee':
            return {
                icon: <RiGiteeFill size={size} color="#c71d23" />,
                displayName: 'Gitee',
            }
        default:
            return {
                icon: null,
                displayName: platformName,
            }
    }
}
