import { $isAdminMode, $isSuperAdminMode, $user } from '@/store/user'
import { $axios, APP_URL, removeToken } from '@/utils/init-axios'
import {
    Avatar,
    Badge,
    Button,
    Group,
    SegmentedControl,
    Switch,
    Text,
    TextInput,
    Tooltip,
} from '@mantine/core'
import { useAtom, useAtomValue } from 'jotai'
import { LabelFor } from '@/components/form/LabelFor'
import { RiAppsLine, RiArrowRightUpLine, RiMoonFill, RiSunLine } from '@remixicon/react'
import { isEmpty } from 'lodash-es'
import { useForm } from '@mantine/form'
import { type ModalOptionsOrProps, showModal } from '@/utils/showModal'
import { notifications } from '@mantine/notifications'
import { $uiSetting } from '@/store/ui'
import { router } from '@/routes'
import { getOAuthPlatformConfig } from '@/utils/oauth'
import { getRoleName } from '@/utils/user/role'

function UserChangePasswordModal(props: ModalOptionsOrProps) {
    const form = useForm({
        mode: 'uncontrolled',
        initialValues: { oldPassword: '', newPassword: '', confirmPassword: '' },
        validate: {
            oldPassword: isEmpty,
            newPassword: isEmpty,
            confirmPassword: isEmpty,
        },
    })

    const handleSubmit = form.onSubmit((values) => {
        const { oldPassword, newPassword, confirmPassword } = values
        if (newPassword !== confirmPassword) {
            notifications.show({
                title: '修改密码失败',
                message: '新密码和确认密码不一致',
                color: 'red',
            })
            return
        }

        $axios.post('/api/change-password', { oldPassword, newPassword }).then(() => {
            notifications.show({
                title: '修改密码成功',
                message: '密码已成功修改',
            })
            props.doClose()
        })
    })

    return (
        <form className="flex justify-between align-center flex-wrap justify-items-end gap-y-2 text-[12px] p-4">
            <LabelFor label="旧密码">
                <TextInput
                    type="password"
                    size="xs"
                    className="w-full"
                    key={form.key('oldPassword')}
                    {...form.getInputProps('oldPassword')}
                    required
                />
            </LabelFor>
            <LabelFor label="新密码">
                <TextInput
                    type="password"
                    size="xs"
                    className="w-full"
                    key={form.key('newPassword')}
                    {...form.getInputProps('newPassword')}
                    required
                />
            </LabelFor>
            <LabelFor label="确认新密码">
                <TextInput
                    type="password"
                    size="xs"
                    className="w-full"
                    key={form.key('confirmPassword')}
                    {...form.getInputProps('confirmPassword')}
                    required
                />
            </LabelFor>
            <Group justify="center" className="w-full mt-4">
                {/* @ts-ignore */}
                <Button variant="light" color="red" fullWidth onClick={handleSubmit}>
                    修改密码
                </Button>
            </Group>
        </form>
    )
}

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

function UserSettingModal(props: ModalOptionsOrProps) {
    const [uiSetting, setUiSetting] = useAtom($uiSetting)
    // const navigate = useNavigate()

    return (
        <form className="flex justify-between align-center flex-wrap justify-items-end gap-y-[8px] text-[12px] p-4">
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
            <LabelFor label="动画效果">
                <Switch
                    defaultChecked={uiSetting.animation}
                    labelPosition="left"
                    classNames={{ body: 'justify-end' }}
                    onChange={(event) =>
                        setUiSetting({ ...uiSetting, animation: event.target.checked })
                    }
                />
            </LabelFor>
            <LabelFor label="操作">
                <Button
                    variant="transparent"
                    size="xs"
                    rightSection={<RiArrowRightUpLine size={16} />}
                    onClick={() => {
                        props.doClose()
                        showModal((options) => ({
                            title: '修改密码',
                            children: <UserChangePasswordModal {...options} />,
                        }))
                    }}
                >
                    修改密码
                </Button>
            </LabelFor>
            <Group justify="center" className="w-full mt-4">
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
    const isSuperAdminMode = useAtomValue($isSuperAdminMode)

    if (!user) {
        return <>Invalid User</>
    }
    const avatarUrl =
        user && user.avatarId !== null ? `${APP_URL}/api/resource/preview/${user!.avatarId}` : null
    const config = getOAuthPlatformConfig(user?.oauthPlatform || '本地', 16)

    const roleBlock = isAdminMode ? <Badge size="xs">{getRoleName(user.role)}</Badge> : null
    return (
        <Button
            variant="subtle"
            className="group p-2! w-full!"
            size="xl"
            onClick={() =>
                showModal((options) => ({
                    title: '用户设置',
                    children: <UserSettingModal {...options} />,
                }))
            }
        >
            <Group>
                <Avatar src={avatarUrl} radius="xl" />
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
