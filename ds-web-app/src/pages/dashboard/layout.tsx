import { sceneApis } from '@/api/scene'
import {
    ActionIcon,
    AppShell,
    Button,
    Group,
    Menu,
    NavLink,
    ScrollArea,
    Text,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import { Outlet, redirect, useLoaderData } from 'react-router'
import {
    RiAddLine,
    RiArrowDownSLine,
    RiDeleteBinLine,
    RiEditLine,
    RiGlobalLine,
    RiGroupLine,
    RiLockLine,
    RiMore2Line,
    RiSparkling2Fill,
} from '@remixicon/react'
import { useAtomValue } from 'jotai'
import { $isAdminMode, $isSuperAdminMode } from '@/store/user'
import { modals } from '@mantine/modals'
import { useMemo, useState } from 'react'
import DbSyncIcon from '@assets/database/db.svg?react'
import { UserButton } from './UserButton'
import { $initScene, $loadedSceneId, type SceneInstance } from '@/store/scene'
import { getFullSceneName } from '@/utils/scene/scene-name'
import { getInviteFromSession } from '@/utils/invite'
import { inviteApis } from '@/api/invite'
import { notifications } from '@mantine/notifications'
import { $newInvitedSceneList, removeNewInviteScene, saveNewInviteScene } from '@/store/invite'
import { loadScene } from '@/utils/scene/scene-operate'
import { store } from '@/store'
import { ALL_GROUPS } from '../modules/all-groups'
import { useModuleNavigation } from '@/hooks/useModuleNavigation'
import { useGetSceneIdAndModule } from '@/hooks/useGetSceneIdAndModule'

export async function dashboardClientLoader() {
    const inviteCode = getInviteFromSession()
    if (inviteCode) {
        const newSceneId = await inviteApis.useInviteCode(inviteCode)
        if (newSceneId) {
            saveNewInviteScene(newSceneId)
            notifications.show({
                title: '授权码使用成功',
                message: inviteCode,
            })
            throw redirect(`/scene/${newSceneId}`)
        } else {
            notifications.show({
                title: '你已被授权访问相关场景，该授权码不会被使用',
                message: inviteCode,
            })
        }
    }
    const sceneGroupList = await sceneApis.getAllGroupList()
    return { sceneGroupList }
}

function ScenePolicyBadge({
    policy,
    isNew,
}: Readonly<{ policy: SceneInstance['policy']; isNew: boolean }>) {
    if (isNew) {
        return (
            <ThemeIcon
                size="xs"
                color="red"
                variant="gradient"
                gradient={{ from: '#20E2D79A', to: '#F9FEA5', deg: 120 }}
            >
                <RiSparkling2Fill size={10} color="var(--ti-color)" />
            </ThemeIcon>
        )
    }
    if (policy === 'public') {
        return (
            <ThemeIcon size="xs" variant="light" color="red">
                <RiGlobalLine size={10} color="var(--ti-color)" />
            </ThemeIcon>
        )
    } else if (policy === 'auth') {
        return (
            <ThemeIcon size="xs" variant="light" color="orange">
                <RiGroupLine size={10} color="var(--ti-color)" />
            </ThemeIcon>
        )
    }
    return (
        <ThemeIcon size="xs" variant="light" color="green">
            <RiLockLine size={10} color="var(--ti-color)" />
        </ThemeIcon>
    )
}

// 带有下拉菜单的 NavLink 组件
function NavLinkWithMenu({
    scene,
    isActive,
    isAdminMode,
    isNew,
    onClick,
    onEdit,
    onDelete,
}: Readonly<{
    scene: SceneInstance
    isActive: boolean
    isAdminMode: boolean
    isNew: boolean
    onClick: () => void
    onEdit: () => void
    onDelete: () => void
}>) {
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
                    if (isNew) {
                        removeNewInviteScene(scene.id)
                    }
                    onClick()
                }}
            >
                <NavLink
                    active={isActive}
                    href="#"
                    className="rounded-xs pointer-events-none max-w-48 truncate"
                    label={scene.name}
                    leftSection={<ScenePolicyBadge policy={scene.policy} isNew={isNew} />}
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
                                <RiMore2Line size={14} color="var(--ai-color)" />
                            </ActionIcon>
                        </Menu.Target>

                        <Menu.Dropdown>
                            <Button
                                variant="subtle"
                                fullWidth
                                justify="flex-start"
                                leftSection={<RiEditLine size={14} color="var(--button-color)" />}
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
                                    <RiDeleteBinLine size={14} color="var(--button-color)" />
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

export function DashboardLayout() {
    const { sceneGroupList } = useLoaderData<GetLoaderData<typeof dashboardClientLoader>>()
    const { navigate, navigateToScene } = useModuleNavigation()
    const isAdminMode = useAtomValue($isAdminMode)
    const isSuperAdminMode = useAtomValue($isSuperAdminMode)
    const newInvitedSceneList = useAtomValue($newInvitedSceneList)
    const nowScene = useAtomValue($initScene)

    const { sceneId, domain } = useGetSceneIdAndModule()

    const nowModuleGroupName = useMemo(() => {
        if (domain) {
            if (nowScene.moduleList) {
                for (const module of nowScene.moduleList) {
                    if (module.domain === domain) {
                        return module.name
                    }
                }
            }
            return '数据库同步工具'
        }
        return null
    }, [domain, nowScene.moduleList])

    // 跳转场景
    const handleSceneClick = (scene: SceneInstance) => {
        if (sceneId === scene.id) {
            return
        }
        loadScene(scene.id).then(() => {
            store.set($loadedSceneId, scene.id)
            navigateToScene(scene.id, ALL_GROUPS.GENERAL_SYNC)
        })
    }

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
                    isActive={nowScene.id === scene.id}
                    isAdminMode={isAdminMode}
                    isNew={newInvitedSceneList.includes(scene.id)}
                    onClick={() => handleSceneClick(scene)}
                    onEdit={() => handleEditScene(scene)}
                    onDelete={() => handleDeleteScene(scene)}
                />
            ))
        }

        // 判断有没有 子级active，如果有则父级opened
        const hasActiveChild = group.scenes?.some((scene) => nowScene.id === scene.id)

        return (
            <NavLink
                key={group.name}
                href="#"
                label={group.name}
                className="rounded-xs"
                defaultOpened={hasActiveChild}
            >
                {group.scenes?.map((scene) => (
                    <NavLinkWithMenu
                        key={scene.id}
                        scene={scene}
                        isActive={nowScene.id === scene.id}
                        isAdminMode={isAdminMode}
                        isNew={newInvitedSceneList.includes(scene.id)}
                        onClick={() => handleSceneClick(scene)}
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
                    <AppShell.Section px="md">
                        <Button
                            variant="light"
                            fullWidth
                            onClick={(event) => {
                                event.preventDefault()
                                navigate('/misc')
                            }}
                        >
                            <NavLink
                                href="#"
                                className="rounded-xs pointer-events-none truncate"
                                label="配置管理"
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
                                <RiAddLine color="var(--ai-color)" />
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
                <AppShell.Section p="md">
                    <Group gap={1}>
                        {nowScene.moduleList &&
                            nowScene.moduleList.length > 0 &&
                            nowModuleGroupName && (
                                <Menu width="target">
                                    <Menu.Target>
                                        <Button
                                            variant="subtle"
                                            size="xs"
                                            fw={500}
                                            c="dimmed"
                                            className="select-none"
                                            leftSection={<DbSyncIcon width={14} height={14} />}
                                            rightSection={
                                                <RiArrowDownSLine
                                                    size={14}
                                                    color="var(--button-color)"
                                                />
                                            }
                                            fullWidth
                                            justify="space-between"
                                        >
                                            {nowModuleGroupName}
                                        </Button>
                                    </Menu.Target>
                                    <Menu.Dropdown>
                                        {nowScene.moduleList.map((module) => (
                                            <Menu.Item
                                                fw={500}
                                                c="dimmed"
                                                className="select-none"
                                                onClick={() => {
                                                    navigateToScene(
                                                        nowScene.id,
                                                        ALL_GROUPS[
                                                            module.domain as keyof typeof ALL_GROUPS
                                                        ],
                                                    )
                                                }}
                                            >
                                                {module.name}
                                            </Menu.Item>
                                        ))}
                                    </Menu.Dropdown>
                                </Menu>
                            )}
                    </Group>
                </AppShell.Section>
            </AppShell.Navbar>
            <AppShell.Main>
                <Outlet />
            </AppShell.Main>
        </AppShell>
    )
}
