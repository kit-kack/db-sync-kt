import type { SceneGroupOrder, SceneVisitor } from '@/api/scene'
import { sceneApis } from '@/api/scene'
import type { SceneGroup, SceneInstance } from '@/store/scene'
import { $loadedSceneId, $nowScene } from '@/store/scene'
import DbSyncIcon from '@assets/database/db.svg?react'
import {
    DragDropContext,
    Draggable,
    Droppable,
    type DraggableProvidedDragHandleProps,
    type DropResult,
} from '@hello-pangea/dnd'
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
    RiDraggable,
    RiEditLine,
    RiFileCopyLine,
    RiMore2Line,
    RiPlugFill,
    RiUploadLine,
} from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useAtomValue } from 'jotai'
import { useEffect, useMemo, useRef, useState } from 'react'
import { Outlet, useLoaderData, useRevalidator } from 'react-router'
import { useGetSceneIdAndModule } from '@/hooks/useGetSceneIdAndModule'
import { useModuleNavigation } from '@/hooks/useModuleNavigation'
import { useSceneConfigModal } from '@/hooks/useSceneConfigModal'
import { store } from '@/store'
import { $isAdminMode, $isSuperAdminMode } from '@/store/user'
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

/** 将未分组固定到分组列表末尾 */
function normalizeSceneGroups(groups: SceneGroup[]) {
    return [
        ...groups.filter((group) => group.type !== 'unknown'),
        ...groups.filter((group) => group.type === 'unknown'),
    ]
}

/** 分组在拖拽上下文中的唯一标识（未分组使用固定占位符，避免与同名分组冲突） */
function getSceneGroupKey(group: SceneGroup) {
    return group.type === 'unknown' ? '__ungrouped__' : group.name
}

/** 分组内场景列表的 Droppable id */
function getSceneDroppableId(group: SceneGroup) {
    return `scenes:${getSceneGroupKey(group)}`
}

/** 转换为重排接口载荷：分组顺序、组内场景顺序，未分组固定末尾 */
function toSceneGroupOrders(groups: SceneGroup[]): SceneGroupOrder[] {
    return normalizeSceneGroups(groups).map((group) => ({
        name: group.type === 'unknown' ? null : group.name,
        sceneIds: (group.scenes ?? []).map((scene) => scene.id),
    }))
}

export async function dashboardClientLoader() {
    const sceneGroupList = await sceneApis.getAllGroupList()
    return { sceneGroupList }
}

// 带有下拉菜单的 NavLink 组件
function NavLinkWithMenu({
    scene,
    isActive,
    isAdminMode,
    onClick,
    onEdit,
    onDelete,
    onExport,
    onCopy,
    dragHandleProps,
}: Readonly<{
    scene: SceneInstance
    isActive: boolean
    isAdminMode: boolean
    onClick: () => void
    onEdit: () => void
    onDelete: () => void
    onExport: () => void
    onCopy: () => void
    /** 管理员拖拽排序手柄的 DnD 属性 */
    dragHandleProps?: DraggableProvidedDragHandleProps | null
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
            {dragHandleProps && (
                <div
                    {...dragHandleProps}
                    aria-label="拖动排序场景"
                    title="拖动排序"
                    className="flex shrink-0 cursor-grab touch-none items-center pl-1 text-(--mantine-color-dimmed) hover:text-(--mantine-color-text)"
                >
                    <RiDraggable size={12} />
                </div>
            )}
            {/* NavLink 占据大部分空间 */}
            <div
                // min-w-0：允许标题在 flex 容器内收缩，避免过长名称把右侧菜单按钮挤出侧边栏
                className="flex-1 min-w-0 cursor-pointer"
                onClick={(event) => {
                    event.preventDefault()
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
                    leftSection={<ScenePolicyBadge policy={scene.policy} />}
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
    const nowScene = useAtomValue($nowScene)

    const { sceneId, domain } = useGetSceneIdAndModule()
    const revalidator = useRevalidator()
    const [navbarWidth, setNavbarWidth] = useState(readNavbarWidth)
    const [resizingNavbar, setResizingNavbar] = useState(false)

    const [visitors, setVisitors] = useState<SceneVisitor[]>([])
    const [importing, setImporting] = useState(false)
    const importFileRef = useRef<HTMLInputElement>(null)

    // 场景树本地顺序：拖拽时先乐观更新，保存成功后由 loader 数据同步
    const [sceneGroups, setSceneGroups] = useState<SceneGroup[]>(() =>
        normalizeSceneGroups(sceneGroupList),
    )
    const [openedGroupNames, setOpenedGroupNames] = useState<Set<string>>(
        () =>
            new Set(
                normalizeSceneGroups(sceneGroupList)
                    .filter(
                        (group) =>
                            group.type !== 'unknown' &&
                            group.scenes?.some((scene) => scene.id === nowScene.id),
                    )
                    .map((group) => group.name),
            ),
    )
    const [savingSceneOrder, setSavingSceneOrder] = useState(false)

    useEffect(() => {
        setSceneGroups(normalizeSceneGroups(sceneGroupList))
    }, [sceneGroupList])

    const activeGroupName = useMemo(
        () =>
            sceneGroups.find(
                (group) =>
                    group.type !== 'unknown' &&
                    group.scenes?.some((scene) => scene.id === nowScene.id),
            )?.name,
        [sceneGroups, nowScene.id],
    )

    // 当前场景所在分组自动展开
    useEffect(() => {
        if (!activeGroupName) {
            return
        }
        setOpenedGroupNames((prev) => {
            if (prev.has(activeGroupName)) {
                return prev
            }
            const next = new Set(prev)
            next.add(activeGroupName)
            return next
        })
    }, [activeGroupName])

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

    // 切换分组展开状态
    const handleGroupOpenedChange = (name: string, opened: boolean) => {
        setOpenedGroupNames((prev) => {
            const next = new Set(prev)
            if (opened) {
                next.add(name)
            } else {
                next.delete(name)
            }
            return next
        })
    }

    // 保存拖拽后的场景树顺序，失败时回滚到拖拽前
    async function persistSceneOrder(nextGroups: SceneGroup[], previousGroups: SceneGroup[]) {
        setSceneGroups(nextGroups)
        setSavingSceneOrder(true)
        try {
            await sceneApis.reorderScenes(toSceneGroupOrders(nextGroups))
            revalidator.revalidate()
        } catch (error) {
            setSceneGroups(previousGroups)
            notifications.show({
                title: '排序保存失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
            revalidator.revalidate()
        } finally {
            setSavingSceneOrder(false)
        }
    }

    // 拖拽结束：更新本地顺序并持久化
    function handleSceneDragEnd(result: DropResult) {
        const { source, destination, type } = result
        if (!destination) {
            return
        }
        if (source.droppableId === destination.droppableId && source.index === destination.index) {
            return
        }
        if (!isAdminMode || savingSceneOrder) {
            return
        }

        const previousGroups = sceneGroups
        let nextGroups = sceneGroups

        if (type === 'GROUP') {
            nextGroups = [...sceneGroups]
            const [movedGroup] = nextGroups.splice(source.index, 1)
            if (!movedGroup) {
                return
            }
            nextGroups.splice(destination.index, 0, movedGroup)
        } else if (type === 'SCENE') {
            const sourceGroupIndex = sceneGroups.findIndex(
                (group) => getSceneDroppableId(group) === source.droppableId,
            )
            const destGroupIndex = sceneGroups.findIndex(
                (group) => getSceneDroppableId(group) === destination.droppableId,
            )
            if (sourceGroupIndex < 0 || destGroupIndex < 0) {
                return
            }
            nextGroups = sceneGroups.map((group) => ({
                ...group,
                scenes: [...(group.scenes ?? [])],
            }))
            const sourceScenes = nextGroups[sourceGroupIndex].scenes!
            const [movedScene] = sourceScenes.splice(source.index, 1)
            if (!movedScene) {
                return
            }
            if (sourceGroupIndex === destGroupIndex) {
                sourceScenes.splice(destination.index, 0, movedScene)
            } else {
                nextGroups[destGroupIndex].scenes!.splice(destination.index, 0, movedScene)
                if (sourceScenes.length === 0) {
                    nextGroups.splice(sourceGroupIndex, 1)
                }
            }
            nextGroups = normalizeSceneGroups(nextGroups)
        } else {
            return
        }

        void persistSceneOrder(nextGroups, previousGroups)
    }

    const sceneDragDisabled = !isAdminMode || savingSceneOrder

    // 渲染分组内的场景列表（支持组内与跨组拖拽）
    const renderSceneItems = (group: SceneGroup) => (
        <Droppable
            droppableId={getSceneDroppableId(group)}
            type="SCENE"
            isDropDisabled={sceneDragDisabled}
        >
            {(provided) => (
                <div ref={provided.innerRef} {...provided.droppableProps}>
                    {(group.scenes ?? []).map((scene, index) => (
                        <Draggable
                            key={scene.id}
                            draggableId={`scene:${scene.id}`}
                            index={index}
                            isDragDisabled={sceneDragDisabled}
                        >
                            {(sceneProvided, sceneSnapshot) => (
                                <div
                                    ref={sceneProvided.innerRef}
                                    {...sceneProvided.draggableProps}
                                    className={sceneSnapshot.isDragging ? 'opacity-60' : undefined}
                                >
                                    <NavLinkWithMenu
                                        scene={scene}
                                        isActive={nowScene.id === scene.id}
                                        isAdminMode={isAdminMode}
                                        dragHandleProps={
                                            isAdminMode ? sceneProvided.dragHandleProps : null
                                        }
                                        onClick={() => handleSceneClick(scene)}
                                        onEdit={() => handleEditScene(scene)}
                                        onDelete={() => handleDeleteScene(scene)}
                                        onExport={() => handleExportScene(scene)}
                                        onCopy={() => handleCopyScene(scene)}
                                    />
                                </div>
                            )}
                        </Draggable>
                    ))}
                    {provided.placeholder}
                </div>
            )}
        </Droppable>
    )

    const namedGroups = sceneGroups.filter((group) => group.type !== 'unknown')
    const ungroupedGroup = sceneGroups.find((group) => group.type === 'unknown')

    // 场景树形列表：分组可拖动排序，场景可在组内及跨组拖动
    const SceneTree = (
        <DragDropContext onDragEnd={handleSceneDragEnd}>
            <Droppable droppableId="scene-groups" type="GROUP" isDropDisabled={sceneDragDisabled}>
                {(provided) => (
                    <div ref={provided.innerRef} {...provided.droppableProps}>
                        {namedGroups.map((group, index) => (
                            <Draggable
                                key={group.name}
                                draggableId={`group:${group.name}`}
                                index={index}
                                isDragDisabled={sceneDragDisabled}
                            >
                                {(groupProvided, groupSnapshot) => (
                                    <div
                                        ref={groupProvided.innerRef}
                                        {...groupProvided.draggableProps}
                                        className={
                                            groupSnapshot.isDragging ? 'opacity-60' : undefined
                                        }
                                    >
                                        <NavLink
                                            href="#"
                                            label={group.name}
                                            className="rounded-xs"
                                            opened={openedGroupNames.has(group.name)}
                                            onChange={(opened) =>
                                                handleGroupOpenedChange(group.name, opened)
                                            }
                                            leftSection={
                                                isAdminMode ? (
                                                    <span
                                                        {...groupProvided.dragHandleProps}
                                                        aria-label="拖动排序分组"
                                                        title="拖动排序"
                                                        className="inline-flex cursor-grab touch-none text-(--mantine-color-dimmed) hover:text-(--mantine-color-text)"
                                                        onClick={(event) =>
                                                            event.stopPropagation()
                                                        }
                                                    >
                                                        <RiDraggable size={12} />
                                                    </span>
                                                ) : undefined
                                            }
                                        >
                                            {renderSceneItems(group)}
                                        </NavLink>
                                    </div>
                                )}
                            </Draggable>
                        ))}
                        {provided.placeholder}
                    </div>
                )}
            </Droppable>
            {/* 未分组固定底部，不参与分组拖拽 */}
            {ungroupedGroup && (
                <div className="mt-1">{renderSceneItems(ungroupedGroup)}</div>
            )}
        </DragDropContext>
    )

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
