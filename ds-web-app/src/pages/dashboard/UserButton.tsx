import { $isAdminMode, $isLocalUser, $user, changePassword } from '@/store/user'
import { loginApis } from '@/api/login'
import { APP_URL, getTokenSync, removeToken } from '@/utils/init-axios'
import {
    Badge,
    Button,
    Group,
    PasswordInput,
    SegmentedControl,
    Stack,
    Text,
    Tooltip,
} from '@mantine/core'
import { useAtom, useAtomValue } from 'jotai'
import { LabelFor } from '@/components/form/LabelFor'
import { RiAppsLine, RiCodeLine, RiDashboardLine, RiMoonFill, RiSunLine } from '@remixicon/react'
import { type ModalOptionsOrProps, showModal } from '@/utils/showModal'
import { $uiSetting } from '@/store/ui'
import { router } from '@/routes'
import { resolveOAuthPlatformDisplay } from '@/utils/oauth'
import { getRoleName } from '@/utils/user/role'
import { SceneMode } from '@/store/scene'
import { useForm } from '@mantine/form'
import { useRequest } from 'ahooks'
import { notifications } from '@mantine/notifications'
import { UserAvatar } from '@/components/UserAvatar'
import { CodeViewModal } from '@/components/CodeViewModal'

const BASE_THEME_LIST = [
    {
        value: 'auto',
        label: (
            <Tooltip label="跟随系统" openDelay={500}>
                <RiAppsLine size={16} className="block" />
            </Tooltip>
        ),
    },
    {
        value: 'light',
        label: (
            <Tooltip label="亮色" openDelay={500}>
                <RiSunLine size={16} className="block" />
            </Tooltip>
        ),
    },
    {
        value: 'dark',
        label: (
            <Tooltip label="暗色" openDelay={500}>
                <RiMoonFill size={16} className="block" />
            </Tooltip>
        ),
    },
]

const PREFER_SCENE_MODE_LIST = [
    {
        value: SceneMode.WORKBENCH,
        label: (
            <Tooltip label="配置工作台" openDelay={500}>
                <RiDashboardLine size={16} className="block" />
            </Tooltip>
        ),
    },
    {
        value: SceneMode.CODE,
        label: (
            <Tooltip label="YAML配置" openDelay={500}>
                <RiCodeLine size={16} className="block" />
            </Tooltip>
        ),
    },
]

function ChangePasswordModal(props: Readonly<ModalOptionsOrProps>) {
    const form = useForm({
        initialValues: {
            newPassword: '',
            confirmPassword: '',
        },
        validate: {
            newPassword: (value) =>
                !value ? '请输入新密码' : value.length < 6 ? '密码至少6位' : null,
            confirmPassword: (value, values) =>
                !value
                    ? '请确认新密码'
                    : value !== values.newPassword
                      ? '两次输入的密码不一致'
                      : null,
        },
    })

    const { loading, run: submitChangePassword } = useRequest(
        async (values: typeof form.values) => {
            await changePassword(values.newPassword)
        },
        {
            manual: true,
            onSuccess: () => {
                notifications.show({
                    title: '修改成功',
                    message: '密码已修改，请重新登录',
                })
                props.doClose()
                removeToken()
                router.navigate('/login', { replace: true })
            },
            onError: (error) => {
                notifications.show({
                    title: '修改失败',
                    message: error.message,
                    color: 'red',
                })
            },
        },
    )

    const handleSubmit = form.onSubmit((values) => {
        submitChangePassword(values)
    })

    return (
        <form onSubmit={handleSubmit} className="p-4">
            <Stack gap="md">
                <PasswordInput
                    label="新密码"
                    placeholder="请输入新密码"
                    required
                    {...form.getInputProps('newPassword')}
                />
                <PasswordInput
                    label="确认新密码"
                    placeholder="请再次输入新密码"
                    required
                    {...form.getInputProps('confirmPassword')}
                />
                <Group justify="flex-end" mt="md">
                    <Button variant="default" onClick={props.doClose}>
                        取消
                    </Button>
                    <Button type="submit" loading={loading}>
                        确定
                    </Button>
                </Group>
            </Stack>
        </form>
    )
}

function UserSettingModal(props: Readonly<ModalOptionsOrProps>) {
    const [uiSetting, setUiSetting] = useAtom($uiSetting)
    const isLocalUser = useAtomValue($isLocalUser)
    // const navigate = useNavigate()
    const mcpConfigJson = JSON.stringify(
        {
            mcpServers: {
                'db-sync-mcp-server': {
                    type: 'http',
                    url: `${APP_URL}/mcp`,
                    headers: {
                        'db-sync-token': getTokenSync() ?? '',
                    },
                },
            },
        },
        null,
        2,
    )
    return (
        <form className="flex justify-between align-center flex-wrap justify-items-end gap-y-2 text-[12px] p-4">
            <LabelFor label="主题">
                <SegmentedControl
                    data={BASE_THEME_LIST}
                    size="xs"
                    withItemsBorders={false}
                    value={uiSetting.theme}
                    onChange={(value) =>
                        setUiSetting({ ...uiSetting, theme: value as 'light' | 'dark' | 'auto' })
                    }
                />
            </LabelFor>
            <LabelFor label="偏好界面模式">
                <SegmentedControl
                    data={PREFER_SCENE_MODE_LIST}
                    size="xs"
                    withItemsBorders={false}
                    value={uiSetting.preferSceneMode}
                    onChange={(value) =>
                        setUiSetting({ ...uiSetting, preferSceneMode: value as SceneMode })
                    }
                />
            </LabelFor>
            <Group justify="center" className="w-full mt-4">
                {isLocalUser && (
                    <Button
                        variant="light"
                        fullWidth
                        onClick={() =>
                            showModal((options) => ({
                                title: '修改密码',
                                children: <ChangePasswordModal {...options} />,
                            }))
                        }
                    >
                        修改密码
                    </Button>
                )}
                <Button
                    variant="light"
                    fullWidth
                    onClick={() =>
                        showModal(() => ({
                            title: 'MCP 配置',
                            size: 'max(50vw, 600px)',
                            children: <CodeViewModal code={mcpConfigJson} language="json" />,
                        }))
                    }
                >
                    获取 MCP 配置
                </Button>
                <Button
                    variant="light"
                    color="red"
                    fullWidth
                    onClick={() => {
                        removeToken()
                        props.doClose()
                        router.navigate('/login', { replace: true })
                    }}
                >
                    退出登录
                </Button>
            </Group>
        </form>
    )
}

export function UserButton() {
    const user = useAtomValue($user)
    const isAdminMode = useAtomValue($isAdminMode)
    const { data: oauthPlatformCatalog = [] } = useRequest(() =>
        loginApis.getOAuthPlatformCatalog(),
    )

    if (!user) {
        return <>Invalid User</>
    }
    const config = resolveOAuthPlatformDisplay(
        user?.oauthPlatform,
        oauthPlatformCatalog,
        16,
        (iconId) => `${APP_URL}/api/resource/preview/${iconId}`,
    )

    const roleBlock = isAdminMode ? <Badge size="xs">{getRoleName(user.role)}</Badge> : null
    return (
        <Button
            variant="subtle"
            className="group p-2! w-full!"
            justify="flex-start"
            size="xl"
            onClick={() =>
                showModal((options) => ({
                    title: '用户设置',
                    children: <UserSettingModal {...options} />,
                }))
            }
        >
            <Group>
                <UserAvatar avatarUrl={user.avatarUrl} radius="xl" />
                <div className="flex-1 justify-start!">
                    <Group gap={2}>
                        <Text size="sm" fw={500} inline>
                            {user.realname}
                        </Text>
                        {roleBlock}
                    </Group>
                    <Text c="dimmed" size="xs" ta="start">
                        {config.displayName}登录
                    </Text>
                </div>
            </Group>
        </Button>
    )
}
