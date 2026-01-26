import { sceneApis } from '@/api/scene'
import {
    ActionIcon,
    AppShell,
    Avatar,
    Badge,
    Button,
    Group,
    Menu,
    NavLink,
    rem,
    ScrollArea,
    Text,
    Tooltip,
    UnstyledButton,
} from '@mantine/core'
import { Outlet, useLoaderData, useLocation, useNavigate } from 'react-router'
import {
    RiAddLine,
    RiDeleteBinLine,
    RiEditLine,
    RiLogoutCircleRLine,
    RiMoreLine,
} from '@remixicon/react'
import { useAtomValue } from 'jotai'
import { $isAdminMode, $isSuperAdminMode, $user } from '@/store/user'
import { APP_URL } from '@/utils/init-axios'
import { getGitPlatformConfig } from '../login/route'
import { modals } from '@mantine/modals'
import { useState } from 'react'
import { $bannerUi } from '@/store/ui'
import DbSvg from 'public/db.svg?react'

export async function dashboardClientLoader() {
    const sceneGroupList = await sceneApis.getAllGroupList()
    return { sceneGroupList }
}

function UserButton() {
    const user = useAtomValue($user)
    const isAdminMode = useAtomValue($isAdminMode)
    const isSuperAdminMode = useAtomValue($isSuperAdminMode)
    const navigate = useNavigate()
    if (!user) {
        return <>Invalid User</>
    }
    const avatarUrl =
        user && user.avatarId !== null ? `${APP_URL}/api/resource/preview/${user!.avatarId}` : null
    const config = getGitPlatformConfig(user?.oauthPlatform || '本地', 16)

    const roleBlock = isAdminMode ? (
        <Badge size="xs">{isSuperAdminMode ? '超级管理员' : '管理员'}</Badge>
    ) : null
    return (
        <UnstyledButton className="group p-2! rounded-xs w-full hover:bg-(--mantine-color-gray-0)!  dark:hover:bg-(--mantine-color-dark-8)!">
            <Group>
                <Avatar src={avatarUrl} radius="xl" />
                <div style={{ flex: 1 }}>
                    <Group gap={2}>
                        <Text size="sm" fw={500} inline>
                            {user.realname}
                        </Text>
                        {roleBlock}
                    </Group>
                    <Text c="dimmed" size="xs">
                        {config.displayName}登录
                    </Text>
                </div>
                <RiLogoutCircleRLine
                    className="opacity-0 group-hover:opacity-100 transition-opacity text-red-400"
                    onClick={() => {
                        navigate('/login')
                    }}
                    size={16}
                />
            </Group>
        </UnstyledButton>
    )
}

// 带有下拉菜单的 NavLink 组件
function NavLinkWithMenu({
    scene,
    isActive,
    isAdminMode,
    onClick,
    onEdit,
    onDelete,
}: {
    scene: { id: string; name: string }
    isActive: boolean
    isAdminMode: boolean
    onClick: () => void
    onEdit: () => void
    onDelete: () => void
}) {
    const [isHovered, setIsHovered] = useState(false)
    const handleEdit = (e: React.MouseEvent) => {
        e.preventDefault()
        e.stopPropagation()
        onEdit()
    }

    const handleDelete = (e: React.MouseEvent) => {
        e.preventDefault()
        e.stopPropagation()
        onDelete()
    }

    const handleMenuClick = (e: React.MouseEvent) => {
        e.preventDefault()
        e.stopPropagation()
    }
    //         style={{
    // 当 hover 时，确保整个容器有统一的背景色
    //     backgroundColor: isHovered
    //         ? isActive
    //             ? 'var(--mantine-color-blue-1)'
    //             : 'var(--mantine-color-gray-0)'
    //         : 'transparent',
    // }}

    return (
        <div
            className={`relative flex items-center group rounded-xs ${
                isActive
                    ? 'bg-(--mantine-color-gray-1)! dark:bg-(--mantine-color-dark-7)! hover:bg-(--mantine-color-gray-2)! dark:hover:bg-(--mantine-color-dark-6)!'
                    : 'hover:bg-(--mantine-color-gray-0)!  dark:hover:bg-(--mantine-color-dark-8)!'
            }`}
            onMouseEnter={() => setIsHovered(true)}
            onMouseLeave={() => setIsHovered(false)}
        >
            {/* NavLink 占据大部分空间 */}
            <div
                className="flex-1 cursor-pointer"
                onClick={(event) => {
                    event.preventDefault()
                    onClick()
                }}
            >
                <NavLink
                    active={isActive}
                    href="#"
                    className="rounded-xs pointer-events-none"
                    label={scene.name}
                    classNames={{
                        root: 'bg-transparent! hover:bg-transparent!',
                    }}
                />
            </div>

            {/* 菜单按钮独立在右侧 */}
            {isAdminMode && (
                <div
                    className="pr-2 rounded-r-xs opacity-0 group-hover:opacity-100 transition-opacity"
                    style={{
                        opacity: isHovered ? 1 : void 0,
                    }}
                    onClick={handleMenuClick}
                >
                    <Menu shadow="md" width={120} position="right-start" variant="subtle">
                        <Menu.Target>
                            <ActionIcon variant="subtle" size="xs" onClick={handleMenuClick}>
                                <RiMoreLine size={14} />
                            </ActionIcon>
                        </Menu.Target>

                        <Menu.Dropdown>
                            <Button
                                variant="subtle"
                                fullWidth
                                justify="flex-start"
                                leftSection={
                                    <RiEditLine style={{ width: rem(14), height: rem(14) }} />
                                }
                                onClick={handleEdit}
                            >
                                编辑
                            </Button>
                            <Button
                                variant="subtle"
                                fullWidth
                                justify="flex-start"
                                color="red"
                                leftSection={
                                    <RiDeleteBinLine style={{ width: rem(14), height: rem(14) }} />
                                }
                                onClick={handleDelete}
                            >
                                删除
                            </Button>
                        </Menu.Dropdown>
                    </Menu>
                </div>
            )}
        </div>
    )
}

function Banner() {
    const bannerUiFunc = useAtomValue($bannerUi)
    if (bannerUiFunc) {
        return bannerUiFunc
    }
    return (
        <Group gap={4}>
            <DbSvg width={14} height={14} />
            <Text size="xs" fw={500} c="dimmed" className="select-none">
                数据库同步工具
            </Text>
        </Group>
    )
}

export function DashboardLayout() {
    const { sceneGroupList } = useLoaderData<GetLoaderData<typeof dashboardClientLoader>>()
    const location = useLocation()
    const navigate = useNavigate()
    const isAdminMode = useAtomValue($isAdminMode)

    // 处理编辑场景
    const handleEditScene = (scene: { id: string; name: string }) => {
        modals.openConfirmModal({
            title: '编辑场景',
            children: <Text size="sm">编辑场景: {scene.name}</Text>,
            labels: { confirm: '确认', cancel: '取消' },
            onConfirm: () => {
                // TODO: 实现编辑逻辑
                console.log('编辑场景:', scene.id)
            },
        })
    }

    // 处理删除场景
    const handleDeleteScene = (scene: { id: string; name: string }) => {
        modals.openConfirmModal({
            title: '删除场景',
            autoFocus: true,
            withOverlay: true,
            zIndex: 1000,
            children: <Text size="sm">确定要删除场景 "{scene.name}" 吗？此操作不可撤销。</Text>,
            labels: { confirm: '删除', cancel: '取消' },
            confirmProps: { color: 'red' },
            onConfirm: () => {
                // TODO: 实现删除逻辑
                console.log('删除场景:', scene.id)
            },
        })
    }

    // 场景树形列表
    const SceneTree = sceneGroupList.map((group) => {
        if (group.type === 'unknown') {
            return group.scenes?.map((scene) => (
                <NavLinkWithMenu
                    key={scene.id}
                    scene={scene}
                    isActive={location.pathname === `/dashboard/${scene.id}`}
                    isAdminMode={isAdminMode}
                    onClick={() => navigate(`/dashboard/${scene.id}`)}
                    onEdit={() => handleEditScene(scene)}
                    onDelete={() => handleDeleteScene(scene)}
                />
            ))
        }
        return (
            <NavLink key={group.name} href="#" label={group.name} className="rounded-xs">
                {group.scenes?.map((scene) => (
                    <NavLinkWithMenu
                        key={scene.id}
                        scene={scene}
                        isActive={location.pathname === `/dashboard/${scene.id}`}
                        isAdminMode={isAdminMode}
                        onClick={() => navigate(`/dashboard/${scene.id}`)}
                        onEdit={() => handleEditScene(scene)}
                        onDelete={() => handleDeleteScene(scene)}
                    />
                ))}
            </NavLink>
        )
    })

    return (
        <AppShell
            layout="alt"
            navbar={{ width: 250, breakpoint: 'sm', collapsed: { mobile: false } }}
            padding="md"
        >
            <AppShell.Navbar>
                <AppShell.Section p="md">
                    <UserButton />
                </AppShell.Section>
                <Group justify="space-between" px="md" pt="md">
                    <Text size="xs" fw={500} c="dimmed">
                        场景
                    </Text>
                    {isAdminMode && (
                        <Tooltip label="创建场景" withArrow position="right">
                            <ActionIcon variant="subtle" size={18}>
                                <RiAddLine />
                            </ActionIcon>
                        </Tooltip>
                    )}
                </Group>
                <AppShell.Section grow my="md" component={ScrollArea} px="md">
                    {SceneTree}
                </AppShell.Section>
                <AppShell.Section p="md">{<Banner />}</AppShell.Section>
            </AppShell.Navbar>
            <AppShell.Main>
                <Outlet />
            </AppShell.Main>
        </AppShell>
    )
}
