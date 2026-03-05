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
import { useEventListener } from 'ahooks'
import { $user } from '@/store/user'
import { getOAuthPlatformConfig } from '@/utils/oauth'
import { DotPattern } from '@/components/ui/dot-background'
import { cn } from '@/utils/tailwind'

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
    const { loginPlatform } = useLoaderData<GetLoaderData<typeof loginLoader>>()
    const navigate = useNavigate()

    const handleOAuthLogin = () => {
        window.open(`${APP_URL}/api/oauth`, '_oauth', 'popup=true,width=800,height=600')
    }

    useEventListener('message', (event) => {
        const data = event.data || {}
        if (data.type === 'dbsync-oauth-success' && data.token) {
            console.log('OAuth 登录成功', data)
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
            {/* <DottedGlowBackground
                className="pointer-events-none mask-radial-to-90% mask-radial-at-center opacity-40 dark:opacity-100"
                opacity={1}
                gap={10}
                radius={1.6}
                colorLightVar="--color-neutral-500"
                glowColorLightVar="--color-neutral-600"
                colorDarkVar="--color-neutral-500"
                glowColorDarkVar="--color-sky-800"
                backgroundOpacity={0}
                speedMin={0.3}
                speedMax={1.6}
                speedScale={1}
            /> */}
            <DotPattern
                grow={true}
                className={cn(
                    '[mask-image:radial-gradient(60vh_circle_at_center,white,transparent)]',
                )}
            />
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
