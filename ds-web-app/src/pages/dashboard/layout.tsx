import { sceneApis } from '@/api/scene'
import {
    ActionIcon,
    AppShell,
    Badge,
    Button,
    Group,
    Menu,
    NavLink,
    rem,
    ScrollArea,
    Text,
    Tooltip,
} from '@mantine/core'
import { Outlet, useLoaderData, useLocation, useNavigate } from 'react-router'
import {
    RiAddLine,
    RiDeleteBinLine,
    RiEditLine,
    RiGlobalLine,
    RiGroupLine,
    RiLockLine,
    RiMore2Line,
} from '@remixicon/react'
import { useAtomValue } from 'jotai'
import { $isAdminMode, $isSuperAdminMode } from '@/store/user'
import { modals } from '@mantine/modals'
import { useState } from 'react'
import { $bannerUi } from '@/store/ui'
import DbSyncIcon from '@assets/database/db.svg?react'
import { UserButton } from './UserButton'
import type { SceneInstance } from '@/store/scene'
import { getFullSceneName } from '@/utils/scene/scene-name'

export async function dashboardClientLoader() {
    const sceneGroupList = await sceneApis.getAllGroupList()
    return { sceneGroupList }
}

function ScenePolicyBadge({ policy }: { policy: SceneInstance['policy'] }) {
    if (policy === 'public') {
        return (
            <Badge size="xs" variant="light" color="red" circle>
                <RiGlobalLine size={10} />
            </Badge>
        )
    } else if (policy === 'auth') {
        return (
            <Badge size="xs" variant="light" color="orange" circle>
                <RiGroupLine size={10} />
            </Badge>
        )
    }
    return (
        <Badge size="xs" variant="light" color="green" circle>
            <RiLockLine size={10} />
        </Badge>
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
    scene: SceneInstance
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
                    className="rounded-xs pointer-events-none max-w-48 truncate"
                    label={scene.name}
                    leftSection={<ScenePolicyBadge policy={scene.policy} />}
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
                                <RiMore2Line size={14} />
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
            <DbSyncIcon width={14} height={14} />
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
    const isSuperAdminMode = useAtomValue($isSuperAdminMode)

    // 处理编辑场景
    const handleEditScene = (scene: SceneInstance) => {
        navigate(`/config/${scene.id}`)
    }

    // 处理删除场景
    const handleDeleteScene = (scene: SceneInstance) => {
        modals.openConfirmModal({
            title: '删除场景',
            autoFocus: true,
            withOverlay: true,
            zIndex: 1000,
            children: (
                <Text size="sm">
                    确定要删除场景 "
                    <Text component="b" fw={500} inline>
                        {getFullSceneName(scene)}
                    </Text>
                    " 吗？此操作不可撤销。
                </Text>
            ),
            labels: { confirm: '删除', cancel: '取消' },
            confirmProps: { color: 'red' },
            onConfirm: () => {
                sceneApis.deleteScene(scene.id).then(() => {
                    console.log('删除场景成功:', scene.id)
                    navigate('/dashboard', {
                        unstable_defaultShouldRevalidate: true,
                    })
                })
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
                    isActive={location.pathname === `/scene/${scene.id}`}
                    isAdminMode={isAdminMode}
                    onClick={() =>
                        navigate(`/scene/${scene.id}`, {
                            replace: true,
                        })
                    }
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
                        isActive={location.pathname === `/scene/${scene.id}`}
                        isAdminMode={isAdminMode}
                        onClick={() =>
                            navigate(`/scene/${scene.id}`, {
                                replace: true,
                            })
                        }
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
                <AppShell.Section p="md" ta="center">
                    <UserButton />
                </AppShell.Section>
                {isSuperAdminMode && (
                    <AppShell.Section grow px="md">
                        <Button
                            variant="light"
                            fullWidth
                            onClick={(event) => {
                                event.preventDefault()
                                navigate('/users')
                            }}
                        >
                            <NavLink
                                href="#"
                                className="rounded-xs pointer-events-none truncate"
                                label="用户管理"
                                classNames={{
                                    root: 'bg-transparent! hover:bg-transparent!',
                                }}
                            />
                        </Button>
                    </AppShell.Section>
                )}
                <Group justify="space-between" px="md" pt="md">
                    <Text size="xs" fw={500} c="dimmed">
                        场景
                    </Text>
                    {isAdminMode && (
                        <Tooltip label="创建场景" withArrow position="right">
                            <ActionIcon
                                variant="subtle"
                                size={18}
                                onClick={() => navigate('/config/new')}
                            >
                                <RiAddLine />
                            </ActionIcon>
                        </Tooltip>
                    )}
                </Group>
                <AppShell.Section
                    grow
                    my="md"
                    component={ScrollArea}
                    px="md"
                    pb="20px"
                    scrollbars="y"
                >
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
