import { loginApis } from '@/api/login'
import { AuthShell } from '@/components/AuthShell'
import { UserAvatar } from '@/components/UserAvatar'
import { store } from '@/store'
import {
    ActionIcon,
    Button,
    Divider,
    Group,
    PasswordInput,
    Popover,
    ScrollArea,
    Stack,
    Text,
    TextInput,
    Title,
    Tooltip,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { RiArrowDownSLine, RiCloseLine, RiLoginBoxLine } from '@remixicon/react'
import { type ActionFunctionArgs, Form, replace, useLoaderData, useNavigate } from 'react-router'
import { APP_URL, setToken } from '@/utils/init-axios'
import { useEventListener, useUnmount } from 'ahooks'
import { useRef, useState } from 'react'
import { $user } from '@/store/user'
import {
    getOAuthPlatformConfig,
    isLocalOAuthPlatform,
    resolveOAuthPlatformDisplay,
} from '@/utils/oauth'
import { getPostLoginPath } from '@/utils/invite'
import {
    getRememberedAccounts,
    rememberAccount,
    removeRememberedAccount,
    type RememberedAccount,
} from '@/utils/rememberedAccounts'

export async function loginLoader() {
    const [loginPlatforms, platformCatalog] = await Promise.all([
        loginApis.getOAuthPlatforms(),
        loginApis.getOAuthPlatformCatalog(),
    ])
    return { loginPlatforms, platformCatalog }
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
            rememberAccount(result.accessToken, result.user)
            notifications.show({
                title: '登录成功',
                message: '欢迎使用数据库同步工具',
            })
            return replace(getPostLoginPath())
        }
    } catch (error) {}
}

export function LoginPage() {
    const { loginPlatforms, platformCatalog } = useLoaderData<typeof loginLoader>()
    const navigate = useNavigate()
    const oauthWatcherRef = useRef<number | null>(null)
    const oauthSucceededRef = useRef(false)
    const [rememberedAccounts, setRememberedAccounts] = useState<RememberedAccount[]>(() =>
        getRememberedAccounts(),
    )
    const [rememberedLoadingUsername, setRememberedLoadingUsername] = useState<string | null>(null)
    const [accountMenuOpened, setAccountMenuOpened] = useState(false)

    const stopOAuthWatcher = () => {
        if (oauthWatcherRef.current !== null) {
            window.clearInterval(oauthWatcherRef.current)
            oauthWatcherRef.current = null
        }
    }

    useUnmount(stopOAuthWatcher)

    const handleRememberedLogin = async (account: RememberedAccount) => {
        if (rememberedLoadingUsername) {
            return
        }
        if (account.expiresAt <= Date.now()) {
            setRememberedAccounts(removeRememberedAccount(account.username))
            notifications.show({
                color: 'red',
                title: '一键登录失败',
                message: '该登录记录已超过一周有效期，请重新登录',
            })
            return
        }
        setRememberedLoadingUsername(account.username)
        try {
            const user = await loginApis.getCurrentUserWithToken(account.token)
            setToken(account.token)
            store.set($user, user)
            setRememberedAccounts(rememberAccount(account.token, user))
            notifications.show({
                title: '登录成功',
                message: '欢迎使用数据库同步工具',
            })
            navigate(getPostLoginPath(), { replace: true })
        } catch (error) {
            const status = (error as Error & { status?: number })?.status
            if (status && status < 500) {
                setRememberedAccounts(removeRememberedAccount(account.username))
            }
            const message =
                error instanceof TypeError
                    ? '无法连接服务器，请稍后重试'
                    : error instanceof Error && error.message
                      ? error.message
                      : '登录状态已失效，请重新登录'
            notifications.show({
                color: 'red',
                title: '一键登录失败',
                message,
            })
        } finally {
            setRememberedLoadingUsername(null)
        }
    }

    const handleRemoveRememberedAccount = (username: string) => {
        const next = removeRememberedAccount(username)
        setRememberedAccounts(next)
        if (next.length === 0) {
            setAccountMenuOpened(false)
        }
    }

    const handleOAuthLogin = (platformId: string) => {
        stopOAuthWatcher()
        oauthSucceededRef.current = false
        const targetUrl = `${APP_URL}/api/oauth?appUrl=${encodeURIComponent(APP_URL)}&platformId=${encodeURIComponent(platformId)}`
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
                    message:
                        '登录窗口已关闭但没有拿到登录结果，请确认浏览器能访问 OAuth 服务地址后重试',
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
            rememberAccount(data.token, data.user)
            notifications.show({
                title: '认证登录成功',
                message: '欢迎使用数据库同步工具',
            })
            navigate(getPostLoginPath(), {
                replace: true,
            })
        }
    })

    return (
        <AuthShell compact>
            <Stack gap={0}>
                <Title
                    order={2}
                    style={{
                        fontSize: 28,
                        lineHeight: 1.25,
                        letterSpacing: '-0.02em',
                        fontWeight: 650,
                    }}
                >
                    欢迎回来
                </Title>
                <Text size="sm" c="dimmed" mt={8}>
                    登录后继续使用数据库同步工具
                </Text>
            </Stack>

            <div className="my-6 h-px w-full shrink-0 bg-(--mantine-color-default-border)" />

            <Form method="post" autoComplete="off">
                <Stack gap="md">
                    <Popover
                        opened={accountMenuOpened && rememberedAccounts.length > 0}
                        onChange={(opened) =>
                            setAccountMenuOpened(rememberedAccounts.length > 0 && opened)
                        }
                        width="target"
                        position="bottom-start"
                        shadow="md"
                        radius="md"
                        withinPortal
                    >
                        <Popover.Target>
                            <TextInput
                                label="用户名"
                                placeholder="请输入用户名"
                                name="username"
                                autoComplete="off"
                                required
                                size="md"
                                radius="md"
                                onClick={() => {
                                    if (rememberedAccounts.length > 0) {
                                        setAccountMenuOpened(true)
                                    }
                                }}
                                onFocus={() => {
                                    if (rememberedAccounts.length > 0) {
                                        setAccountMenuOpened(true)
                                    }
                                }}
                                rightSectionPointerEvents="none"
                                rightSection={
                                    rememberedAccounts.length > 0 ? (
                                        <Group gap={4} wrap="nowrap">
                                            <Text size="xs" c="dimmed">
                                                {rememberedAccounts.length}
                                            </Text>
                                            <RiArrowDownSLine
                                                size={14}
                                                style={{
                                                    color: 'var(--mantine-color-dimmed)',
                                                    transform: accountMenuOpened
                                                        ? 'rotate(180deg)'
                                                        : 'none',
                                                    transition: 'transform 150ms ease',
                                                }}
                                            />
                                        </Group>
                                    ) : null
                                }
                            />
                        </Popover.Target>
                        <Popover.Dropdown p="xs">
                            <Stack gap={4}>
                                <Group justify="space-between" gap="xs" px={4}>
                                    <Text size="xs" c="dimmed" fw={500}>
                                        最近登录
                                    </Text>
                                    <Text size="xs" c="dimmed">
                                        点击账号即可一键登录
                                    </Text>
                                </Group>
                                <ScrollArea.Autosize
                                    mah={210}
                                    type="auto"
                                    scrollbars="y"
                                    offsetScrollbars
                                    scrollbarSize={6}
                                    overscrollBehavior="contain"
                                >
                                    <Stack gap={2} pr={2}>
                                        {rememberedAccounts.map((account, index) => {
                                            const isOAuth = !isLocalOAuthPlatform(
                                                account.user.oauthPlatform,
                                            )
                                            const platformDisplay = isOAuth
                                                ? resolveOAuthPlatformDisplay(
                                                      account.user.oauthPlatform,
                                                      platformCatalog,
                                                      14,
                                                      (iconId) =>
                                                          `${APP_URL}/api/resource/preview/${iconId}`,
                                                  )
                                                : null
                                            const methodText = isOAuth
                                                ? `${platformDisplay?.displayName || 'OAuth'}登录`
                                                : '本地登录'
                                            return (
                                                <div key={account.username}>
                                                    {index > 0 && <Divider my={2} />}
                                                    <Group gap="xs" wrap="nowrap" px={4} py={6}>
                                                        <UserAvatar
                                                            avatarUrl={account.user.avatarUrl}
                                                            size="sm"
                                                            radius="xl"
                                                        />
                                                        <div style={{ flex: 1, minWidth: 0 }}>
                                                            <Text size="sm" fw={500} truncate>
                                                                {account.user.realname ||
                                                                    account.username}
                                                            </Text>
                                                            <Group gap={4} wrap="nowrap">
                                                                {platformDisplay?.icon}
                                                                <Text size="xs" c="dimmed" truncate>
                                                                    @{account.username} · {methodText}
                                                                </Text>
                                                            </Group>
                                                        </div>
                                                        <Button
                                                            type="button"
                                                            size="xs"
                                                            variant="light"
                                                            loading={
                                                                rememberedLoadingUsername ===
                                                                account.username
                                                            }
                                                            disabled={
                                                                !!rememberedLoadingUsername &&
                                                                rememberedLoadingUsername !==
                                                                    account.username
                                                            }
                                                            onClick={() =>
                                                                handleRememberedLogin(account)
                                                            }
                                                        >
                                                            一键登录
                                                        </Button>
                                                        <Tooltip label="移除记录">
                                                            <ActionIcon
                                                                type="button"
                                                                variant="subtle"
                                                                color="gray"
                                                                aria-label={`移除 ${account.username}`}
                                                                onClick={() =>
                                                                    handleRemoveRememberedAccount(
                                                                        account.username,
                                                                    )
                                                                }
                                                            >
                                                                <RiCloseLine size={14} />
                                                            </ActionIcon>
                                                        </Tooltip>
                                                    </Group>
                                                </div>
                                            )
                                        })}
                                    </Stack>
                                </ScrollArea.Autosize>
                            </Stack>
                        </Popover.Dropdown>
                    </Popover>

                    <PasswordInput
                        label="密码"
                        placeholder="请输入密码"
                        name="password"
                        autoComplete="new-password"
                        required
                        size="md"
                        radius="md"
                    />

                    <Button
                        type="submit"
                        fullWidth
                        size="md"
                        radius="md"
                        mt="xs"
                        leftSection={<RiLoginBoxLine size={16} />}
                    >
                        登录
                    </Button>
                </Stack>
            </Form>

            {loginPlatforms.length > 0 && (
                <>
                    <Divider label="或者" labelPosition="center" my="md" />

                    <Stack gap="xs">
                        {loginPlatforms.map((platform) => {
                            const iconUrl = platform.iconId
                                ? `${APP_URL}/api/resource/preview/${platform.iconId}`
                                : undefined
                            const platformConfig = getOAuthPlatformConfig(
                                platform.platform,
                                20,
                                iconUrl,
                            )
                            return (
                                <Button
                                    key={platform.id}
                                    variant="subtle"
                                    color="gray"
                                    fullWidth
                                    size="md"
                                    radius="md"
                                    onClick={() => handleOAuthLogin(platform.id)}
                                    leftSection={platformConfig.icon}
                                >
                                    使用 {platformConfig.displayName} 登录
                                </Button>
                            )
                        })}
                    </Stack>
                </>
            )}
        </AuthShell>
    )
}
