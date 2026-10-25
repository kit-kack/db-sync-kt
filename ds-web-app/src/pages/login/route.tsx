import { loginApis } from '@/api/login'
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
import { type ActionFunctionArgs, Form, replace, useLoaderData, useNavigate } from 'react-router'
import { APP_URL, setToken } from '@/utils/init-axios'
import { useEventListener, useUnmount } from 'ahooks'
import { useRef } from 'react'
import { $user } from '@/store/user'
import { getOAuthPlatformConfig } from '@/utils/oauth'

export async function loginLoader() {
    const loginPlatform = await loginApis.getOAuthPlatform()
    return { loginPlatform }
}

export async function loginAction({ request }: ActionFunctionArgs) {
    const formData = await request.formData()
    const username = formData.get('username') as string
    const password = formData.get('password') as string

    try {
        const result = await loginApis.login({ username, password })
        if (result) {
            setToken(result.accessToken)
            store.set($user, result.user)
            notifications.show({
                title: '登录成功',
                message: '欢迎使用数据库同步工具',
            })
            return replace('/dashboard')
        }
    } catch (error) {}
}

export function LoginPage() {
    const { loginPlatform } = useLoaderData<typeof loginLoader>()
    const navigate = useNavigate()
    const oauthWatcherRef = useRef<number | null>(null)
    const oauthSucceededRef = useRef(false)

    const stopOAuthWatcher = () => {
        if (oauthWatcherRef.current !== null) {
            window.clearInterval(oauthWatcherRef.current)
            oauthWatcherRef.current = null
        }
    }

    useUnmount(stopOAuthWatcher)

    const handleOAuthLogin = () => {
        stopOAuthWatcher()
        oauthSucceededRef.current = false
        const targetUrl = `${APP_URL}/api/oauth?appUrl=${encodeURIComponent(APP_URL)}`
        const win = window.open(targetUrl, '_oauth', 'popup=true,width=800,height=600')
        if (!win) {
            notifications.show({
                color: 'red',
                title: '无法打开登录窗口',
                message: '浏览器拦截了弹出窗口，请允许本站点弹出窗口后重试',
            })
            return
        }
        // 登录失败时弹窗会停在错误页或被直接关掉，opener 收不到任何消息，这里兜底提示
        oauthWatcherRef.current = window.setInterval(() => {
            if (!win.closed) {
                return
            }
            stopOAuthWatcher()
            if (!oauthSucceededRef.current) {
                notifications.show({
                    color: 'red',
                    title: 'OAuth 登录未完成',
                    message: '登录窗口已关闭但没有拿到登录结果，请确认浏览器能访问 OAuth 服务地址后重试',
                })
            }
        }, 1000)
    }

    useEventListener('message', (event) => {
        const data = event.data || {}
        if (data.type === 'dbsync-oauth-success' && data.token) {
            console.log('OAuth 登录成功', data)
            oauthSucceededRef.current = true
            stopOAuthWatcher()
            setToken(data.token)
            store.set($user, data.user)
            notifications.show({
                title: '认证登录成功',
                message: '欢迎使用数据库同步工具',
            })
            navigate('/dashboard', {
                replace: true,
            })
        }
    })

    return (
        <Center h="100vh">
            <Paper className="relative z-10" shadow="md" p="xl" radius="md" w={400}>
                <Stack gap="md">
                    <Title order={3} ta="center" mb="md">
                        数据库同步工具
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
                                const platformConfig = getOAuthPlatformConfig(loginPlatform)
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
