import type { SceneVisitor } from '@/api/scene'
import { sceneApis } from '@/api/scene'
import type { SceneInstance } from '@/store/scene'
import { $loadedSceneId, $nowScene } from '@/store/scene'
import DbSyncIcon from '@assets/database/db.svg?react'
import {
    ActionIcon,
    AppShell,
    Avatar,
    Button,
    Group,
    Menu,
    NavLink,
    ScrollArea,
    Stack,
    Text,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import { modals } from '@mantine/modals'
import { notifications } from '@mantine/notifications'
import {
    RiAddLine,
    RiAppsLine,
    RiArrowDownSLine,
    RiDeleteBinLine,
    RiDownloadLine,
    RiEditLine,
    RiFileCopyLine,
    RiMore2Line,
    RiPlugFill,
    RiUploadLine,
} from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useAtomValue } from 'jotai'
import { useMemo, useRef, useState } from 'react'
import { Outlet, redirect, useLoaderData, useRevalidator } from 'react-router'
import { inviteApis } from '@/api/invite'
import { useGetSceneIdAndModule } from '@/hooks/useGetSceneIdAndModule'
import { useModuleNavigation } from '@/hooks/useModuleNavigation'
import { useSceneConfigModal } from '@/hooks/useSceneConfigModal'
import { store } from '@/store'
import { $newInvitedSceneList, removeNewInviteScene, saveNewInviteScene } from '@/store/invite'
import { $isAdminMode, $isSuperAdminMode } from '@/store/user'
import { getInviteFromSession } from '@/utils/invite'
import { downloadTextFile, toSafeFilename } from '@/utils/download'
import { getFullSceneName } from '@/utils/scene/scene-name'
import { loadScene } from '@/utils/scene/scene-operate'
import { ALL_GROUPS } from '../modules/all-groups'
import { UserButton } from './UserButton'
import { UserAvatar } from '@/components/UserAvatar'
import { SceneAccessControl } from '@/components/SceneAccessControl'
import { ScenePolicyBadge } from '@/components/ScenePolicyBadge'
import { SCENE_POLICY_META, type ScenePolicy } from '@/components/scene-policy'

const NAVBAR_WIDTH_KEY = 'db-sync:dashboard-navbar-width'
const DEFAULT_NAVBAR_WIDTH = 280
const MIN_NAVBAR_WIDTH = 180
const MAX_NAVBAR_WIDTH = 520

function readNavbarWidth() {
    if (typeof window === 'undefined') return DEFAULT_NAVBAR_WIDTH
    const saved = Number(window.localStorage.getItem(NAVBAR_WIDTH_KEY))
    if (Number.isFinite(saved) && saved >= MIN_NAVBAR_WIDTH && saved <= MAX_NAVBAR_WIDTH) {
        return saved
    }
    return DEFAULT_NAVBAR_WIDTH
}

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

// 带有下拉菜单的 NavLink 组件
function NavLinkWithMenu({
    scene,
    isActive,
    isAdminMode,
    isNew,
    onClick,
    onEdit,
    onDelete,
    onExport,
    onCopy,
}: Readonly<{
    scene: SceneInstance
    isActive: boolean
    isAdminMode: boolean
    isNew: boolean
    onClick: () => void
    onEdit: () => void
    onDelete: () => void
    onExport: () => void
    onCopy: () => void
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

    const handleExport = (e: React.MouseEvent) => {
        e.preventDefault()
        e.stopPropagation()
        onExport()
    }

    const handleCopy = (e: React.MouseEvent) => {
        e.preventDefault()
        e.stopPropagation()
        onCopy()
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
                // min-w-0：允许标题在 flex 容器内收缩，避免过长名称把右侧菜单按钮挤出侧边栏
                className="flex-1 min-w-0 cursor-pointer"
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
                    noWrap
                    title={scene.name}
                    className="rounded-xs pointer-events-none w-full"
                    label={scene.name}
                    leftSection={<ScenePolicyBadge policy={scene.policy} isNew={isNew} />}
                    classNames={{
                        root: 'bg-transparent! hover:bg-transparent!',
                        body: 'min-w-0',
                        label: 'truncate',
                    }}
                />
            </div>

            {/* 菜单按钮独立在右侧 */}
            {isAdminMode && (
                <div
                    // shrink-0：按钮宽度固定，不参与收缩，防止被长名称挤出容器
                    className="shrink-0 pr-2 rounded-r-xs opacity-0 group-hover:opacity-100 transition-opacity"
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
                                leftSection={
                                    <RiFileCopyLine size={14} color="var(--button-color)" />
                                }
                                onClick={handleCopy}
                            >
                                复制
                            </Button>
                            <Button
                                variant="subtle"
                                fullWidth
                                justify="flex-start"
                                leftSection={
                                    <RiDownloadLine size={14} color="var(--button-color)" />
                                }
                                onClick={handleExport}
                            >
                                导出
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
    const { sceneGroupList } = useLoaderData<typeof dashboardClientLoader>()
    const { navigate, navigateToScene } = useModuleNavigation()
    const openSceneConfigModal = useSceneConfigModal()
    const isAdminMode = useAtomValue($isAdminMode)
    const isSuperAdminMode = useAtomValue($isSuperAdminMode)
    const newInvitedSceneList = useAtomValue($newInvitedSceneList)
    const nowScene = useAtomValue($nowScene)

    const { sceneId, domain } = useGetSceneIdAndModule()
    const revalidator = useRevalidator()
    const [navbarWidth, setNavbarWidth] = useState(readNavbarWidth)
    const [resizingNavbar, setResizingNavbar] = useState(false)

    const [visitors, setVisitors] = useState<SceneVisitor[]>([])
    const [importing, setImporting] = useState(false)
    const importFileRef = useRef<HTMLInputElement>(null)

    useRequest(
        async () => {
            if (!sceneId || !domain) {
                setVisitors([])
                return []
            }
            const activeVisitors = await sceneApis.visitScene(sceneId, domain)
            setVisitors(activeVisitors)
            return activeVisitors
        },
        {
            pollingInterval: 5_000,
            refreshDeps: [sceneId, domain],
        },
    )

    // 拖拽左侧场景栏右边缘调整宽度，双击恢复默认宽度
    function startResizeNavbar(event: React.PointerEvent<HTMLDivElement>) {
        event.preventDefault()
        const startX = event.clientX
        const startWidth = navbarWidth
        let latestWidth = startWidth
        const handleMove = (moveEvent: PointerEvent) => {
            latestWidth = Math.min(
                MAX_NAVBAR_WIDTH,
                Math.max(MIN_NAVBAR_WIDTH, startWidth + moveEvent.clientX - startX),
            )
            setNavbarWidth(latestWidth)
        }
        const handleEnd = () => {
            window.removeEventListener('pointermove', handleMove)
            window.removeEventListener('pointerup', handleEnd)
            window.removeEventListener('pointercancel', handleEnd)
            document.body.style.cursor = ''
            document.body.style.userSelect = ''
            setResizingNavbar(false)
            window.localStorage.setItem(NAVBAR_WIDTH_KEY, String(latestWidth))
        }
        document.body.style.cursor = 'col-resize'
        document.body.style.userSelect = 'none'
        setResizingNavbar(true)
        window.addEventListener('pointermove', handleMove)
        window.addEventListener('pointerup', handleEnd)
        window.addEventListener('pointercancel', handleEnd)
    }

    function resetNavbarWidth() {
        setNavbarWidth(DEFAULT_NAVBAR_WIDTH)
        window.localStorage.removeItem(NAVBAR_WIDTH_KEY)
    }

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
        openSceneConfigModal(scene.id)
    }

    // 处理复制场景：打开新建场景弹窗并带上来源场景，保存时复制来源场景的配置、密码与模块
    const handleCopyScene = (scene: SceneInstance) => {
        openSceneConfigModal('new', { copyFromSceneId: scene.id })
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

    // 处理导出场景
    const handleExportScene = async (scene: SceneInstance) => {
        try {
            const yaml = await sceneApis.exportScene(scene.id)
            // 导出文件后缀 .dbml，内容仍是 YAML
            downloadTextFile(toSafeFilename(scene.name || 'scene', 'dbml'), yaml)
            notifications.show({
                title: '导出成功',
                message: `场景「${scene.name}」配置已导出`,
            })
        } catch (error) {
            console.error('导出场景失败:', error)
        }
    }

    // 处理导入场景
    const handleImportScene = async (event: React.ChangeEvent<HTMLInputElement>) => {
        const file = event.currentTarget.files?.[0]
        // 置空以便重复选择同一个文件
        event.currentTarget.value = ''
        if (!file) {
            return
        }
        setImporting(true)
        try {
            const yaml = await file.text()
            const importedScene = await sceneApis.importScene(yaml)
            notifications.show({
                title: '导入成功',
                message: `场景「${importedScene.name}」已导入`,
            })
            revalidator.revalidate()
            openSceneConfigModal(importedScene.id)
        } catch (error) {
            console.error('导入场景失败:', error)
        } finally {
            setImporting(false)
        }
    }

    // 切换场景访问权限：立即保存，并刷新侧边栏的场景标记
    async function handleScenePolicyChange(policy: ScenePolicy) {
        if (!sceneId) {
            return
        }
        const previousPolicy = nowScene.policy
        store.set($nowScene, { ...nowScene, policy })
        try {
            await sceneApis.saveScene({ id: sceneId, policy })
            notifications.show({
                title: '访问权限已更新',
                message: `当前场景的访问权限已切换为「${SCENE_POLICY_META[policy].label}」`,
            })
            revalidator.revalidate()
        } catch (error) {
            store.set($nowScene, { ...nowScene, policy: previousPolicy })
            notifications.show({
                title: '权限更新失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
        }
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
                    onExport={() => handleExportScene(scene)}
                    onCopy={() => handleCopyScene(scene)}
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
                        onExport={() => handleExportScene(scene)}
                        onCopy={() => handleCopyScene(scene)}
                    />
                ))}
            </NavLink>
        )
    })

    return (
        <AppShell
            layout="alt"
            navbar={{ width: navbarWidth, breakpoint: 'sm', collapsed: { mobile: false } }}
            padding="md"
        >
            <AppShell.Navbar>
                <div
                    role="separator"
                    aria-orientation="vertical"
                    aria-label="调整侧边栏宽度"
                    title="拖动调整侧边栏宽度，双击恢复默认"
                    onPointerDown={startResizeNavbar}
                    onDoubleClick={resetNavbarWidth}
                    onMouseEnter={(event) => {
                        if (!resizingNavbar) {
                            event.currentTarget.style.background =
                                'var(--mantine-color-default-border)'
                        }
                    }}
                    onMouseLeave={(event) => {
                        if (!resizingNavbar) {
                            event.currentTarget.style.background = 'transparent'
                        }
                    }}
                    style={{
                        position: 'absolute',
                        top: 0,
                        right: -2,
                        width: 6,
                        height: '100%',
                        cursor: 'col-resize',
                        touchAction: 'none',
                        zIndex: 200,
                        background: resizingNavbar
                            ? 'var(--mantine-color-blue-5)'
                            : 'transparent',
                        transition: resizingNavbar ? undefined : 'background 150ms ease',
                    }}
                />
                <AppShell.Section p="md" ta="center">
                    <UserButton />
                </AppShell.Section>
                {isSuperAdminMode && (
                    <AppShell.Section py="xs" px="md">
                        <Button
                            variant="light"
                            fullWidth
                            leftSection={<RiAppsLine size={16} color="var(--button-color)" />}
                            onClick={(event) => {
                                event.preventDefault()
                                navigate('/misc')
                            }}
                        >
                            平台配置
                        </Button>
                    </AppShell.Section>
                )}
                {isAdminMode && (
                    <AppShell.Section px="md">
                        <Button
                            variant="light"
                            fullWidth
                            leftSection={<RiPlugFill size={16} color="var(--button-color)" />}
                            onClick={(event) => {
                                event.preventDefault()
                                navigate('/interceptor')
                            }}
                        >
                            拦截器配置
                        </Button>
                    </AppShell.Section>
                )}
                <Group justify="space-between" px="md" pt="md">
                    <Text size="xs" fw={500} c="dimmed">
                        场景
                    </Text>
                    {isAdminMode && (
                        <Group gap={4}>
                            <Tooltip label="创建场景" withArrow position="right">
                                <ActionIcon
                                    variant="subtle"
                                    size={18}
                                    onClick={() => openSceneConfigModal('new')}
                                >
                                    <RiAddLine color="var(--ai-color)" />
                                </ActionIcon>
                            </Tooltip>
                            <Tooltip label="导入场景" withArrow position="right">
                                <ActionIcon
                                    variant="subtle"
                                    size={18}
                                    loading={importing}
                                    onClick={() => importFileRef.current?.click()}
                                >
                                    <RiUploadLine color="var(--ai-color)" />
                                </ActionIcon>
                            </Tooltip>
                            <input
                                ref={importFileRef}
                                type="file"
                                accept=".dbml"
                                hidden
                                onChange={handleImportScene}
                            />
                        </Group>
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
                <div className="fixed bottom-2 pl-4 z-20 flex items-center gap-3">
                    {isAdminMode && sceneId && nowScene.id === sceneId && (
                        <SceneAccessControl
                            sceneId={sceneId}
                            sceneName={nowScene.name}
                            policy={nowScene.policy}
                            onPolicyChange={handleScenePolicyChange}
                        />
                    )}
                    {visitors.length > 0 && (
                        <Group gap={4}>
                            <Tooltip
                                classNames={{
                                    tooltip:
                                        'text-[var(--mantine-color-text)]! bg-[var(--mantine-color-body)]!',
                                }}
                                label={
                                    <Stack>
                                        {visitors.map((visitor, index) => (
                                            <Group
                                                key={`${visitor.username}@${visitor.ip}${index}`}
                                            >
                                                <UserAvatar
                                                    avatarUrl={visitor.avatarUrl}
                                                    radius="xl"
                                                    size="sm"
                                                    className={
                                                        visitor.current
                                                            ? 'ring-2 ring-blue-500'
                                                            : void 0
                                                    }
                                                />
                                                <Text size="sm">
                                                    {visitor.username}
                                                    <Text c="gray" size="sm" inline>
                                                        ({visitor.ip})
                                                    </Text>
                                                </Text>
                                            </Group>
                                        ))}
                                    </Stack>
                                }
                            >
                                <Avatar.Group spacing="xs">
                                    {visitors.slice(0, 5).map((visitor, index) => (
                                        <UserAvatar
                                            key={`${visitor.username}@${visitor.ip}${index}`}
                                            avatarUrl={visitor.avatarUrl}
                                            radius="xl"
                                            size="xs"
                                            className={
                                                visitor.current ? 'ring-2 ring-blue-500' : void 0
                                            }
                                        />
                                    ))}
                                    {visitors.length > 5 && (
                                        <Avatar radius="xl" size="xs" variant="transparent">
                                            +{visitors.length - 5}
                                        </Avatar>
                                    )}
                                </Avatar.Group>
                            </Tooltip>
                            <Text size="xs" className="select-none">
                                正在访问
                            </Text>
                        </Group>
                    )}
                </div>
            </AppShell.Main>
        </AppShell>
    )
}
