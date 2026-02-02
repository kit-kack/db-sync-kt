import { sceneApis } from '@/api/scene'
import { inviteApis, type InviteCode, type InviteUser } from '@/api/invite'
import type { SceneInstance } from '@/store/scene'
import type { ModuleRootTemplate } from '@/store/module-template'
import {
    ActionIcon,
    AppShell,
    Autocomplete,
    Avatar,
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
    Table,
    Text,
    TextInput,
    Tooltip,
} from '@mantine/core'
import { type LoaderFunctionArgs, useLoaderData, useNavigate } from 'react-router'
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
import { APP_URL } from '@/utils/init-axios'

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
        const currentModudle = scene.moduleList.find((item) => item.domain === template.domain)
        if (currentModudle) {
            template.enabled = true
            template.profile = currentModudle.profile
        } else {
            template.enabled = false
        }

        if (template.domain === 'GENERAL_SYNC') {
            template.disabled = true
            template.enabled = true
        }
    }

    return {
        initData,
        scene,
    }
}

export function SceneConfigPage() {
    const { initData, scene } = useLoaderData<typeof sceneConfigClientLoader>()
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
    })
    const navigate = useNavigate()

    // 从 initData 中提取分组选项
    const groupOptions = initData?.groupList || []

    // 加载邀请数据
    useEffect(() => {
        if (editingScene.policy === 'auth' && editingScene.id) {
            loadInviteData()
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
            (event.target as HTMLElement)!.closest(
                '.template-profile-action,.template-profile-dropdown',
            )
        )
            return
        updateTemplates((draft) => {
            const template = draft.find((item) => item.domain === templateDomain)
            if (template) {
                template.enabled = !template.enabled
            }
        })
    }

    // 生成邀请码
    const handleGenerateInviteCode = async () => {
        if (!editingScene.id) {
            notifications.show({
                title: '生成失败',
                message: '请先保存场景',
                color: 'red',
            })
            return
        }

        try {
            await inviteApis.generateInviteCode({
                sceneId: editingScene.id,
                day: inviteForm.day,
                count: inviteForm.count,
            })
            notifications.show({
                title: '生成成功',
                message: '邀请码已生成',
                color: 'green',
            })
            closeInviteModal()
            loadInviteData()
        } catch (error) {
            notifications.show({
                title: '生成失败',
                message: '生成邀请码失败',
                color: 'red',
            })
        }
    }

    // 删除邀请码
    const handleDeleteInviteCode = async (inviteCode: string) => {
        try {
            await inviteApis.deleteInviteCode(inviteCode)
            notifications.show({
                title: '删除成功',
                message: '邀请码已删除',
                color: 'green',
            })
            loadInviteData()
        } catch (error) {
            notifications.show({
                title: '删除失败',
                message: '删除邀请码失败',
                color: 'red',
            })
        }
    }

    // 删除用户邀请
    const handleDeleteUser = async (userId: string) => {
        if (!editingScene.id) return
        try {
            await inviteApis.deleteInvite({
                sceneId: editingScene.id,
                userList: [userId],
            })
            notifications.show({
                title: '删除成功',
                message: '用户已移除',
                color: 'green',
            })
            loadInviteData()
        } catch (error) {
            notifications.show({
                title: '删除失败',
                message: '移除用户失败',
                color: 'red',
            })
        }
    }

    // 复制邀请码
    const handleCopyInviteCode = (inviteCode: string) => {
        doCopyAction(`${APP_URL}/invite/${inviteCode}`)
        // navigator.clipboard.writeText(inviteCode)
        // notifications.show({
        //     title: '复制成功',
        //     message: '邀请码已复制到剪贴板',
        //     color: 'green',
        // })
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
        // revalidate data
        navigate(`/scene/${savedScene.id}`, {
            unstable_defaultShouldRevalidate: true,
            replace: true,
        })
    }

    return (
        <AppShell>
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
                                    />
                                ))}
                            </SimpleGrid>
                        </Input.Wrapper>
                    </Box>

                    <Input.Wrapper label="访问权限" description="选择场景的访问权限">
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
                                <Divider label="邀请管理" labelPosition="left" mb="md" />

                                {/* 邀请码管理 */}
                                <Card withBorder mb="md">
                                    <Group justify="space-between" mb="md">
                                        <Text fw={500}>邀请码列表</Text>
                                        <Button
                                            size="xs"
                                            leftSection={<RiAddLine size={14} />}
                                            onClick={openInviteModal}
                                            disabled={!editingScene.id}
                                        >
                                            生成邀请码
                                        </Button>
                                    </Group>

                                    {inviteData.inviteCodeList.length > 0 ? (
                                        <Table>
                                            <Table.Thead>
                                                <Table.Tr>
                                                    <Table.Th>邀请码</Table.Th>
                                                    <Table.Th>过期时间</Table.Th>
                                                    <Table.Th>剩余次数</Table.Th>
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
                                                                <Tooltip label="复制邀请码">
                                                                    <ActionIcon
                                                                        size="xs"
                                                                        variant="subtle"
                                                                        onClick={() =>
                                                                            handleCopyInviteCode(
                                                                                code.inviteCode,
                                                                            )
                                                                        }
                                                                    >
                                                                        <RiFileCopyLine size={12} />
                                                                    </ActionIcon>
                                                                </Tooltip>
                                                            </Group>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <Text size="sm">
                                                                {code.expireTime
                                                                    ? new Date(
                                                                          code.expireTime,
                                                                      ).toLocaleDateString()
                                                                    : '永不过期'}
                                                            </Text>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <Text size="sm">
                                                                {code.remainCount ?? '无限制'}
                                                            </Text>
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
                                                                <RiDeleteBinLine size={14} />
                                                            </ActionIcon>
                                                        </Table.Td>
                                                    </Table.Tr>
                                                ))}
                                            </Table.Tbody>
                                        </Table>
                                    ) : (
                                        <Text size="sm" c="dimmed" ta="center" py="md">
                                            暂无邀请码
                                        </Text>
                                    )}
                                </Card>

                                {/* 用户列表 */}
                                <Card withBorder>
                                    <Text fw={500} mb="md">
                                        已邀请用户
                                    </Text>

                                    {inviteData.userList.length > 0 ? (
                                        <Table>
                                            <Table.Thead>
                                                <Table.Tr>
                                                    <Table.Th>用户</Table.Th>
                                                    <Table.Th>邀请码</Table.Th>
                                                    <Table.Th>加入时间</Table.Th>
                                                    <Table.Th>操作</Table.Th>
                                                </Table.Tr>
                                            </Table.Thead>
                                            <Table.Tbody>
                                                {inviteData.userList.map((user) => (
                                                    <Table.Tr key={user.username}>
                                                        <Table.Td>
                                                            <Group gap="sm">
                                                                <Avatar
                                                                    size="sm"
                                                                    src={user.avatarId}
                                                                />
                                                                <div>
                                                                    <Text size="sm" fw={500}>
                                                                        {user.realname ||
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
                                                                ).toLocaleDateString()}
                                                            </Text>
                                                        </Table.Td>
                                                        <Table.Td>
                                                            <ActionIcon
                                                                color="red"
                                                                variant="subtle"
                                                                size="sm"
                                                                onClick={() =>
                                                                    handleDeleteUser(user.username)
                                                                }
                                                            >
                                                                <RiDeleteBinLine size={14} />
                                                            </ActionIcon>
                                                        </Table.Td>
                                                    </Table.Tr>
                                                ))}
                                            </Table.Tbody>
                                        </Table>
                                    ) : (
                                        <Text size="sm" c="dimmed" ta="center" py="md">
                                            暂无邀请用户
                                        </Text>
                                    )}
                                </Card>
                            </Box>
                        )}
                    </Input.Wrapper>

                    {/* 生成邀请码弹窗 */}
                    <Modal
                        opened={inviteModalOpened}
                        onClose={closeInviteModal}
                        title="生成邀请码"
                        size="sm"
                    >
                        <Stack gap="md">
                            <NumberInput
                                label="有效期（天）"
                                description="邀请码的有效期，-1表示永不过期"
                                value={inviteForm.day}
                                onChange={(value) =>
                                    setInviteForm({ ...inviteForm, day: Number(value) || -1 })
                                }
                                min={0}
                                max={365}
                            />

                            <NumberInput
                                label="使用次数"
                                description="邀请码可使用的次数，-1表示无限制"
                                value={inviteForm.count}
                                onChange={(value) =>
                                    setInviteForm({ ...inviteForm, count: Number(value) || -1 })
                                }
                                min={0}
                                max={1000}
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
                    <Button variant="outline" onClick={() => navigate(-1)}>
                        取消
                    </Button>
                    <Button onClick={handleSubmit}>保存场景配置</Button>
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
}: {
    template: ModuleRootTemplate
    isSelected: boolean
    onClick: (e: React.MouseEvent<HTMLDivElement>) => void
}) {
    return (
        <Card
            shadow="sm"
            padding="md"
            radius="md"
            withBorder
            className={`cursor-pointer transition-all duration-200 ${
                isSelected
                    ? `${template.disabled ? '' : 'border-blue-500!'} bg-blue-50! dark:bg-blue-900/20!`
                    : 'hover:border-gray-400! hover:shadow-md!'
            }`}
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
                                    <Menu.Item key={index}>{profile}</Menu.Item>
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
                <Badge variant="light" color="green" circle>
                    <RiLockLine size={12} />
                </Badge>
                <Text size="sm">草稿</Text>
            </Center>
        ),
    },

    {
        value: 'auth',
        label: (
            <Center className="gap-1">
                <Badge variant="light" color="orange" circle>
                    <RiGroupLine size={12} />
                </Badge>
                <Text size="sm">受邀访问</Text>
            </Center>
        ),
    },
    {
        value: 'public',
        label: (
            <Center className="gap-1">
                <Badge variant="light" color="red" circle>
                    <RiGlobalLine size={12} />
                </Badge>

                <Text size="sm">公开</Text>
            </Center>
        ),
    },
]
