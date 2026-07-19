import { $isAdminMode, $user } from '@/store/user'
import { APP_URL, removeToken } from '@/utils/init-axios'
import { Avatar, Badge, Button, Group, SegmentedControl, Text, Tooltip } from '@mantine/core'
import { useAtom, useAtomValue } from 'jotai'
import { LabelFor } from '@/components/form/LabelFor'
import { RiAppsLine, RiCodeLine, RiListView, RiMoonFill, RiSunLine } from '@remixicon/react'
import { type ModalOptionsOrProps, showModal } from '@/utils/showModal'
import { $uiSetting } from '@/store/ui'
import { router } from '@/routes'
import { getOAuthPlatformConfig } from '@/utils/oauth'
import { getRoleName } from '@/utils/user/role'
import { SceneMode } from '@/store/scene'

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
    value: SceneMode.VISUAL, label: (
      <Tooltip label="可视化" openDelay={500}>
          <RiListView size={16} className="block" />
      </Tooltip>
    ) },
  {
    value: SceneMode.CODE, label: (
      <Tooltip label="YAML配置" openDelay={500}>
          <RiCodeLine size={16} className="block" />
      </Tooltip>
    ) },

]

function UserSettingModal(props: Readonly<ModalOptionsOrProps>) {
    const [uiSetting, setUiSetting] = useAtom($uiSetting)
    // const navigate = useNavigate()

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
