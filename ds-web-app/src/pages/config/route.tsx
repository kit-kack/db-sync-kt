import { sceneApis } from '@/api/scene'
import { inviteApis, type InviteCode, type InviteUser } from '@/api/invite'
import { $sceneId, type SceneInstance } from '@/store/scene'
import {
    ActionIcon,
    AppShell,
    Autocomplete,
    Badge,
    Box,
    Button,
    Card,
    Center,
    Divider,
    Group,
    Input,
    Menu,
    Modal,
    NumberInput,
    ScrollArea,
    SegmentedControl,
    SimpleGrid,
    Stack,
    Switch,
    Table,
    Text,
    TextInput,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import { type LoaderFunctionArgs, useLoaderData, useParams } from 'react-router'
import { useEffect, useState } from 'react'
import {
    RiAddLine,
    RiDeleteBinLine,
    RiFileCopyLine,
    RiGlobalLine,
    RiGroupLine,
    RiLockLine,
} from '@remixicon/react'
import { useImmer } from 'use-immer'
import { notifications } from '@mantine/notifications'
import { useDisclosure } from '@mantine/hooks'
import { doCopyAction } from '@/hooks/useCopy'
import { WEB_URL } from '@/utils/init-axios'
import { ALL_GROUPS } from '../modules/all-groups'
import type { ModuleRootTemplate } from '../modules/type'
import { store } from '@/store'
import { useModuleNavigation } from '@/hooks/useModuleNavigation'
import { UserAvatar } from '@/components/UserAvatar'

export async function sceneConfigClientLoader(loader: LoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    const [initData, scene] = await Promise.all([
        sceneApis.getInitData(),
        sceneId === 'new' ? Promise.resolve({} as SceneInstance) : sceneApis.details(sceneId),
    ])

    scene.moduleList = scene.moduleList || []

    for (const template of initData.templateList) {
        const currentModule = scene.moduleList.find((item) => item.domain === template.domain)
        if (currentModule) {
            template.enabled = true
            template.profile = currentModule.profile
        } else {
            template.enabled = false
        }

        if (template.domain === ALL_GROUPS.GENERAL_SYNC.group) {
            template.enabled = true
            template.disabled = sceneId !== 'new'
        }
    }

    return {
        initData,
        scene,
    }
}

export function SceneConfigPage() {
    const { initData, scene } = useLoaderData<typeof sceneConfigClientLoader>()
    const { sceneId } = useParams()
    const [editingScene, setEditingScene] = useState(scene)
    const [templates, updateTemplates] = useImmer(initData.templateList)
    const [inviteData, setInviteData] = useState<{
        inviteCodeList: InviteCode[]
        userList: InviteUser[]
    }>({ inviteCodeList: [], userList: [] })
    const [inviteModalOpened, { open: openInviteModal, close: closeInviteModal }] =
        useDisclosure(false)
    const [inviteForm, setInviteForm] = useState({
        day: 7,
        count: 10,
        // 生成的授权码默认只读，需要显式勾选才授予编辑保存权限
        canEdit: false,
    })
    // 正在切换编辑权限的用户，用于禁用对应开关
    const [permissionUpdatingUser, setPermissionUpdatingUser] = useState<string | null>(null)
    const { navigate, navigateToScene } = useModuleNavigation()

    // 从 initData 中提取分组选项
    const groupOptions = initData?.groupList || []

    useEffect(() => {
        setEditingScene({ ...scene, now: Date.now() })
        updateTemplates([...initData.templateList])
    }, [sceneId])

    // 加载授权数据
    useEffect(() => {
        if (editingScene.policy === 'auth' && editingScene.id) {
            loadInviteData()
        } else {
            setInviteData({ inviteCodeList: [], userList: [] })
        }
    }, [editingScene.policy, editingScene.id])

    const loadInviteData = async () => {
        if (!editingScene.id) return
        try {
            const data = await inviteApis.getInviteOverview(editingScene.id)
            setInviteData(data)
        } catch (error) {
            console.error('Failed to load invite data:', error)
        }
    }

    // 处理模块选择
    const handleTemplateSelect = (
        templateDomain: string,
        event: React.MouseEvent<HTMLDivElement>,
    ) => {
        if (
            (event.target as HTMLElement).closest(
                '.template-profile-action,.template-profile-dropdown',
            )
        )
            return
        if (templateDomain === ALL_GROUPS.GENERAL_SYNC.group) return
        updateTemplates((draft) => {
            const template = draft.find(
                (item: ModuleRootTemplate) => item.domain === templateDomain,
            )
            if (template) {
                template.enabled = !template.enabled
            }
        })
    }

    // 处理模块切换profile
    const handleTemplateProfileSwitch = (templateDomain: string, profile: string) => {
        updateTemplates((draft) => {
            const template = draft.find(
                (item: ModuleRootTemplate) => item.domain === templateDomain,
            )
            if (template) {
                template.profile = profile
            }
        })
    }

    // 生成授权码
    const handleGenerateInviteCode = async () => {
        if (!editingScene.id) {
            notifications.show({
                title: '生成失败',
                message: '请先保存场景',
                color: 'red',
            })
            return
        }

        await inviteApis.generateInviteCode({
            sceneId: editingScene.id,
            day: inviteForm.day,
            count: inviteForm.count,
            canEdit: inviteForm.canEdit,
        })

        closeInviteModal()
        loadInviteData()
    }

    // 切换已授权用户的编辑保存权限
    const handleToggleUserEditPermission = async (username: string, canEdit: boolean) => {
        if (!editingScene.id) return
        setPermissionUpdatingUser(username)
        try {
            await inviteApis.updateInviteEditPermission({
                sceneId: editingScene.id,
                username,
                canEdit,
            })
            await loadInviteData()
            notifications.show({
                title: '权限已更新',
                message: canEdit
                    ? `已允许 ${username} 编辑保存该场景`
                    : `已禁止 ${username} 编辑保存该场景`,
            })
        } catch (error) {
            notifications.show({
                title: '权限更新失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
            // 失败时重新拉取，避免开关状态与服务端不一致
            await loadInviteData()
        } finally {
            setPermissionUpdatingUser(null)
        }
    }

    // 删除授权码
    const handleDeleteInviteCode = async (inviteCode: string) => {
        await inviteApis.deleteInviteCode(inviteCode)
        loadInviteData()
    }

    // 删除用户授权
    const handleDeleteUser = async (userId: string) => {
        if (!editingScene.id) return
        await inviteApis.deleteInvite({
            sceneId: editingScene.id,
            userList: [userId],
        })
        notifications.show({
            title: '删除成功',
            message: '用户已移除',
        })
        loadInviteData()
    }

    // 复制授权码
    const handleCopyInviteCode = (inviteCode: string) => {
        doCopyAction(`${WEB_URL}?invite=${inviteCode}`)
    }

    function handleClose() {
        const sceneId = store.get($sceneId)
        if (sceneId) {
            navigateToScene(sceneId, ALL_GROUPS.GENERAL_SYNC)
        } else {
            navigate('/', {
                replace: true,
            })
        }
    }

    async function handleSubmit() {
        // 校验名称
        if (!editingScene.name) {
            notifications.show({
                title: '保存失败',
                message: '场景名称不能为空',
                color: 'red',
            })
            return
        }
        const moduleList = templates.filter((mt) => mt.enabled)
        // @ts-ignore
        const sceneInstance = {
            ...editingScene,
            configuration: null,
            moduleList,
        } as SceneInstance

        const savedScene = await sceneApis.saveScene(sceneInstance)
        setEditingScene(savedScene)
        // revalidate data
        notifications.show({ title: '保存成功', message: '场景已保存' })
        navigate(`/config/${savedScene.id}`, {
            unstable_defaultShouldRevalidate: true,
            replace: true,
        })
    }

    return (
        <AppShell key={sceneId}>
            <AppShell.Main component={ScrollArea} my="md" px="md" pb="100px">
                <form className="space-y-6">
                    {/* 场景基本信息 */}
                    <Input.Wrapper label="场景配置" description="选择分组并输入场景名称">
                        <Group
                            gap={0}
                            className="border border-gray-300 rounded-md overflow-hidden"
                        >
                            <Autocomplete
                                placeholder="选择分组"
                                data={groupOptions}
                                key={'scene-group-' + sceneId + editingScene.now}
                                value={editingScene.groupName}
                                onChange={(value) =>
                                    setEditingScene({ ...editingScene, groupName: value })
                                }
                                className="shrink-0"
                                styles={{
                                    input: {
                                        border: 'none',
                                        borderRadius: 0,
                                        borderRight: '1px solid var(--mantine-color-gray-3)',
                                        minWidth: '150px',
                                        maxWidth: '200px',
                                    },
                                }}
                            />
                            <TextInput
                                placeholder="输入场景名称"
                                key={'scene-name-' + sceneId + editingScene.now}
                                value={editingScene.name}
                                onChange={(event) =>
                                    setEditingScene({
                                        ...editingScene,
                                        name: event.currentTarget.value,
                                    })
                                }
                                className="flex-1"
                                styles={{
                                    input: {
                                        border: 'none',
                                        borderRadius: 0,
                                    },
                                }}
                            />
                        </Group>
                    </Input.Wrapper>

                    <Box>
                        <Input.Wrapper label="选择模块">
                            <SimpleGrid
                                cols={{ base: 1, sm: 2, md: 3, lg: 4 }}
                                spacing="md"
                                mt="sm"
                            >
                                {templates.map((template) => (
                                    <ModuleCard
                                        key={template.domain}
                                        template={template}
                                        isSelected={template.enabled || false}
                                        onClick={(event: React.MouseEvent<HTMLDivElement>) =>
                                            handleTemplateSelect(template.domain, event)
                                        }
                                        onSwitchProfile={(profile) =>
                                            handleTemplateProfileSwitch(template.domain, profile)
                                        }
                                    />
                                ))}
                            </SimpleGrid>
                        </Input.Wrapper>
                    </Box>

                    <Input.Wrapper
                        label="访问权限"
                        description="选择场景的访问权限；受邀用户的编辑保存权限在下方授权管理中单独控制"
                    >
                        <SegmentedControl
                            data={PRESET_POLICY_LIST}
                            value={editingScene.policy}
                            withItemsBorders={false}
                            onChange={(value) =>
                                setEditingScene({ ...editingScene, policy: value })
                            }
                        />

                        {editingScene.policy === 'auth' && (
                            <Box mt="md">
                                <Divider label="授权管理" labelPosition="left" mb="md" />

                                {/* 授权码管理 */}
                                <Card withBorder mb="md" shadow="xs">
                                    <Group justify="space-between" mb="md">
                                        <Text fw={500}>授权码列表</Text>
                                        <Button
                                            size="xs"
                                            leftSection={
                                                <RiAddLine size={14} color="var(--button-color)" />
                                            }
                                            onClick={openInviteModal}
                                            disabled={!editingScene.id}
                                        >
                                            生成授权码
                                        </Button>
                                    </Group>

                                    {inviteData.inviteCodeList.length > 0 ? (
                                        <Table>
                                            <Table.Thead>
                                                <Table.Tr>
                                                    <Table.Th>授权码</Table.Th>
                                                    <Table.Th>过期时间</Table.Th>
                                                    <Table.Th>剩余次数</Table.Th>
                                                    <Table.Th>编辑保存</Table.Th>
                                                    <Table.Th>操作</Table.Th>
                                                </Table.Tr>
                                            </Table.Thead>
                                            <Table.Tbody>
                                                {inviteData.inviteCodeList.map((code) => (
                                                    <Table.Tr key={code.inviteCode}>
                                                        <Table.Td>
                                                            <Group gap="xs">
                                                                <Text size="sm" ff="monospace">
                                                                    {code.inviteCode}
                                                                </Text>
                                                                <Tooltip label="复制授权码">
                                                                    <ActionIcon
                                                                        size="xs"
                                                                        variant="subtle"
                                                                        onClick={() =>
                                                                            handleCopyInviteCode(
                                                                                code.inviteCode,
                                                                            )
                                                                        }
                                                                    >
                                                                        <RiFileCopyLine
                                                                            size={12}
                                                                            color="var(--ai-color)"
                                                                        />
                                                                    </ActionIcon>
                                                                </Tooltip>
                                                            </Group>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <Text size="sm">
                                                                {code.expireTime
                                                                    ? new Date(
                                                                          code.expireTime,
                                                                      ).toLocaleString()
                                                                    : '永不过期'}
                                                            </Text>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <Text size="sm">
                                                                {code.remainCount ?? '无限制'}
                                                            </Text>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <Badge
                                                                size="sm"
                                                                variant="light"
                                                                color={code.canEdit ? 'green' : 'gray'}
                                                            >
                                                                {code.canEdit ? '可保存' : '不可保存'}
                                                            </Badge>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <ActionIcon
                                                                color="red"
                                                                variant="subtle"
                                                                size="sm"
                                                                onClick={() =>
                                                                    handleDeleteInviteCode(
                                                                        code.inviteCode,
                                                                    )
                                                                }
                                                            >
                                                                <RiDeleteBinLine
                                                                    size={14}
                                                                    color="var(--ai-color)"
                                                                />
                                                            </ActionIcon>
                                                        </Table.Td>
                                                    </Table.Tr>
                                                ))}
                                            </Table.Tbody>
                                        </Table>
                                    ) : (
                                        <Text size="sm" c="dimmed" ta="center" py="md">
                                            暂无授权码
                                        </Text>
                                    )}
                                </Card>

                                {/* 用户列表 */}
                                <Card withBorder>
                                    <Text fw={500} mb={4}>
                                        已授权用户
                                    </Text>
                                    <Text size="xs" c="dimmed" mb="md">
                                        开关控制该用户能否保存本场景的配置；关闭后仍可编辑和查看，但无法保存。管理员与超级管理员始终可保存。
                                    </Text>

                                    {inviteData.userList.length > 0 ? (
                                        <Table>
                                            <Table.Thead>
                                                <Table.Tr>
                                                    <Table.Th>用户</Table.Th>
                                                    <Table.Th>授权码</Table.Th>
                                                    <Table.Th>加入时间</Table.Th>
                                                    <Table.Th>编辑保存</Table.Th>
                                                    <Table.Th>操作</Table.Th>
                                                </Table.Tr>
                                            </Table.Thead>
                                            <Table.Tbody>
                                                {inviteData.userList.map((user) => {
                                                    const detail = user.user
                                                    return (
                                                        <Table.Tr key={user.username}>
                                                            <Table.Td>
                                                                <Group gap="sm">
                                                                    <UserAvatar
                                                                        size="sm"
                                                                        avatarUrl={detail?.avatarUrl}
                                                                    />
                                                                    <div>
                                                                        <Text size="sm" fw={500}>
                                                                            {detail?.realname ||
                                                                                user.username}
                                                                        </Text>
                                                                        <Text size="xs" c="dimmed">
                                                                            {user.username}
                                                                        </Text>
                                                                    </div>
                                                                </Group>
                                                            </Table.Td>
                                                            <Table.Td>
                                                                <Text size="sm" ff="monospace">
                                                                    {user.inviteCode}
                                                                </Text>
                                                            </Table.Td>
                                                            <Table.Td>
                                                                <Text size="sm">
                                                                    {new Date(
                                                                        user.createTime,
                                                                    ).toLocaleString()}
                                                                </Text>
                                                            </Table.Td>
                                                            <Table.Td>
                                                                <Group gap="xs" wrap="nowrap">
                                                                    <Switch
                                                                        size="sm"
                                                                        checked={user.canEdit === true}
                                                                        disabled={
                                                                            permissionUpdatingUser ===
                                                                            user.username
                                                                        }
                                                                        onChange={(event) =>
                                                                            handleToggleUserEditPermission(
                                                                                user.username,
                                                                                event.currentTarget
                                                                                    .checked,
                                                                            )
                                                                        }
                                                                        aria-label={`切换 ${user.username} 的编辑保存权限`}
                                                                    />
                                                                    <Text size="xs" c="dimmed">
                                                                        {user.canEdit
                                                                            ? '可保存'
                                                                            : '不可保存'}
                                                                    </Text>
                                                                </Group>
                                                            </Table.Td>
                                                            <Table.Td>
                                                                <ActionIcon
                                                                    color="red"
                                                                    variant="subtle"
                                                                    size="sm"
                                                                    onClick={() =>
                                                                        handleDeleteUser(
                                                                            user.username,
                                                                        )
                                                                    }
                                                                >
                                                                    <RiDeleteBinLine
                                                                        size={14}
                                                                        color="var(--ai-color)"
                                                                    />
                                                                </ActionIcon>
                                                            </Table.Td>
                                                        </Table.Tr>
                                                    )
                                                })}
                                            </Table.Tbody>
                                        </Table>
                                    ) : (
                                        <Text size="sm" c="dimmed" ta="center" py="md">
                                            暂无授权用户
                                        </Text>
                                    )}
                                </Card>
                            </Box>
                        )}
                    </Input.Wrapper>

                    {/* 生成授权码弹窗 */}
                    <Modal
                        opened={inviteModalOpened}
                        onClose={closeInviteModal}
                        title="生成授权码"
                        size="sm"
                    >
                        <Stack gap="md">
                            <NumberInput
                                label="有效期（天）"
                                description="授权码的有效期，不填表示永不过期"
                                value={inviteForm.day}
                                onChange={(value) =>
                                    setInviteForm({ ...inviteForm, day: value as number })
                                }
                                min={0}
                                max={365}
                            />

                            <NumberInput
                                label="使用次数"
                                description="授权码可使用的次数，不填表示无限制"
                                value={inviteForm.count}
                                onChange={(value) =>
                                    setInviteForm({ ...inviteForm, count: value as number })
                                }
                                min={0}
                                max={1000}
                            />

                            <Switch
                                label="允许编辑保存"
                                description="开启后，使用该授权码加入的用户可以保存本场景的配置；关闭后仍可编辑和查看，但无法保存。"
                                checked={inviteForm.canEdit}
                                onChange={(event) =>
                                    setInviteForm({
                                        ...inviteForm,
                                        canEdit: event.currentTarget.checked,
                                    })
                                }
                            />

                            <Group justify="flex-end" mt="md">
                                <Button variant="outline" onClick={closeInviteModal}>
                                    取消
                                </Button>
                                <Button onClick={handleGenerateInviteCode}>生成</Button>
                            </Group>
                        </Stack>
                    </Modal>
                </form>
            </AppShell.Main>
            <AppShell.Footer p="md" className="border-t">
                <Group justify="flex-end">
                    <Button variant="outline" onClick={handleClose}>
                        关闭
                    </Button>
                    <Button onClick={handleSubmit}>保存</Button>
                </Group>
            </AppShell.Footer>
        </AppShell>
    )
}

// 模块卡片组件
function ModuleCard({
    template,
    isSelected,
    onClick,
    onSwitchProfile,
}: Readonly<{
    template: ModuleRootTemplate
    isSelected: boolean
    onClick: (e: React.MouseEvent<HTMLDivElement>) => void
    onSwitchProfile: (profile: string) => void
}>) {
    return (
        <Card
            shadow="sm"
            padding="md"
            radius="md"
            withBorder
            className={`cursor-pointer transition-all duration-200  ${
                isSelected
                    ? `${template.disabled ? '' : 'border-(--mantine-primary-color-filled)!'} bg-(--mantine-primary-color-light)! `
                    : ''
            } ${template.disabled ? '' : 'hover:border-gray-400! hover:bg-(--mantine-primary-color-light-hover)! hover:shadow-md!'}`}
            onClick={template.disabled ? void 0 : onClick}
        >
            <Stack gap="xs">
                <Group justify="space-between" align="flex-start">
                    <Text fw={500} size="sm" className="flex-1">
                        {template.name}
                    </Text>
                    {template.enabled && (
                        <Menu disabled={template.disabled}>
                            <Menu.Target>
                                <Badge
                                    size="xs"
                                    variant="light"
                                    color="green"
                                    className="template-profile-action"
                                >
                                    {template.profile}
                                </Badge>
                            </Menu.Target>
                            <Menu.Dropdown className="template-profile-dropdown">
                                <Menu.Label>切换预设</Menu.Label>
                                {template.logicProfileList?.map((profile, index) => (
                                    <Menu.Item key={index} onClick={() => onSwitchProfile(profile)}>
                                        {profile}
                                    </Menu.Item>
                                ))}
                            </Menu.Dropdown>
                        </Menu>
                    )}
                </Group>

                <Text size="xs" c="dimmed" lineClamp={2}>
                    {template.desc || '暂无描述'}
                </Text>

                {/* {template.logicProfileList && template.logicProfileList.length > 0 && (
                    <Group gap={4}>
                        {template.logicProfileList.slice(0, 3).map((profile, index) => (
                            <Badge key={index} size="xs" variant="dot" color="gray">
                                {profile}
                            </Badge>
                        ))}
                        {template.logicProfileList.length > 3 && (
                            <Text size="xs" c="dimmed">
                                +{template.logicProfileList.length - 3}
                            </Text>
                        )}
                    </Group>
                )} */}
            </Stack>
        </Card>
    )
}

const PRESET_POLICY_LIST = [
    {
        value: 'draft',
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="light" color="green">
                    <RiLockLine size={12} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">草稿</Text>
            </Center>
        ),
    },

    {
        value: 'auth',
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="light" color="orange">
                    <RiGroupLine size={12} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">受邀访问</Text>
            </Center>
        ),
    },
    {
        value: 'public',
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="light" color="red">
                    <RiGlobalLine size={12} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">公开</Text>
            </Center>
        ),
    },
]
