import { inviteApis, type InviteCode, type InviteUser } from '@/api/invite'
import { UserAvatar } from '@/components/UserAvatar'
import { doCopyAction } from '@/hooks/useCopy'
import { WEB_URL } from '@/utils/init-axios'
import {
    ActionIcon,
    Badge,
    Button,
    Card,
    Group,
    Menu,
    Modal,
    NumberInput,
    Stack,
    Switch,
    Table,
    Text,
    ThemeIcon,
    UnstyledButton,
} from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { notifications } from '@mantine/notifications'
import {
    RiAddLine,
    RiArrowUpSLine,
    RiCheckLine,
    RiDeleteBinLine,
    RiFileCopyLine,
    RiShareLine,
    RiUserAddLine,
} from '@remixicon/react'
import { useCallback, useState } from 'react'
import { POLICY_LIST, resolvePolicyMeta, type ScenePolicy } from './scene-policy'
import { ScenePolicyBadge } from './ScenePolicyBadge'

export interface SceneAccessControlProps {
    /** 场景 ID */
    sceneId?: string
    sceneName?: string
    policy?: string
    /** 是否允许切换访问权限、管理邀请；非管理员只能查看 */
    canManage?: boolean
    /**
     * 切换访问权限，由调用方决定是否立即保存；返回 Promise 时菜单项保持禁用直到完成
     */
    onPolicyChange: (policy: ScenePolicy) => void | Promise<void>
}

/**
 * 场景访问权限入口
 *
 * 页面底部的胶囊入口展示当前访问策略，点击向上弹出策略菜单用于切换；
 * 当前为受邀访问时菜单底部出现「邀请访问」，点击打开邀请管理弹窗。
 */
export function SceneAccessControl({
    sceneId,
    sceneName,
    policy,
    canManage = true,
    onPolicyChange,
}: Readonly<SceneAccessControlProps>) {
    const [switching, setSwitching] = useState(false)
    const [inviteOpened, { open: openInviteDialog, close: closeInviteDialog }] =
        useDisclosure(false)
    const [inviteLoading, setInviteLoading] = useState(false)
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

    function getInviteUserKey(user: InviteUser) {
        return `${user.username}:${user.oauthPlatform || 'local'}`
    }

    const effectivePolicy = (policy ?? 'draft') as ScenePolicy
    const meta = resolvePolicyMeta(effectivePolicy)

    const loadInviteData = useCallback(async () => {
        if (!sceneId) return
        setInviteLoading(true)
        try {
            setInviteData(await inviteApis.getInviteOverview(sceneId))
        } catch (error) {
            notifications.show({
                title: '授权信息加载失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
        } finally {
            setInviteLoading(false)
        }
    }, [sceneId])

    async function handleSelectPolicy(next: ScenePolicy) {
        if (!canManage || switching || next === effectivePolicy) return
        setSwitching(true)
        try {
            await onPolicyChange(next)
        } finally {
            setSwitching(false)
        }
    }

    // 打开邀请访问弹窗，同时拉取授权数据
    function handleOpenInvite() {
        openInviteDialog()
        if (sceneId && canManage) {
            void loadInviteData()
        }
    }

    // 关闭弹窗时清空授权数据，下次打开重新拉取
    function handleCloseInvite() {
        closeInviteDialog()
        setInviteData({ inviteCodeList: [], userList: [] })
    }

    // 生成授权码
    async function handleGenerateInviteCode() {
        if (!sceneId) return
        try {
            await inviteApis.generateInviteCode({
                sceneId,
                day: inviteForm.day,
                count: inviteForm.count,
                canEdit: inviteForm.canEdit,
            })
            closeInviteModal()
            await loadInviteData()
            notifications.show({
                title: '授权码已生成',
                message: '复制授权码发给受邀用户，对方确认加入后即可访问场景',
            })
        } catch (error) {
            notifications.show({
                title: '生成授权码失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
        }
    }

    // 切换已授权用户的编辑保存权限
    async function handleToggleUserEditPermission(user: InviteUser, canEdit: boolean) {
        if (!sceneId) return
        setPermissionUpdatingUser(getInviteUserKey(user))
        try {
            await inviteApis.updateInviteEditPermission({
                sceneId,
                username: user.username,
                oauthPlatform: user.oauthPlatform,
                canEdit,
            })
            await loadInviteData()
            notifications.show({
                title: '权限已更新',
                message: canEdit
                    ? `已允许 ${user.username} 编辑保存该场景`
                    : `已禁止 ${user.username} 编辑保存该场景`,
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
    async function handleDeleteInviteCode(inviteCode: string) {
        try {
            await inviteApis.deleteInviteCode(inviteCode)
            await loadInviteData()
            notifications.show({ title: '删除成功', message: '授权码已失效' })
        } catch (error) {
            notifications.show({
                title: '删除授权码失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
        }
    }

    // 删除用户授权
    async function handleDeleteUser(user: InviteUser) {
        if (!sceneId) return
        try {
            await inviteApis.deleteInvite({
                sceneId,
                userList: [{ username: user.username, oauthPlatform: user.oauthPlatform }],
            })
            await loadInviteData()
            notifications.show({ title: '删除成功', message: '用户已移除' })
        } catch (error) {
            notifications.show({
                title: '移除用户失败',
                message: error instanceof Error ? error.message : '请求异常',
                color: 'red',
            })
        }
    }

    // 复制授权码
    function handleCopyInviteCode(inviteCode: string) {
        doCopyAction(`${WEB_URL}?invite=${inviteCode}`)
    }

    return (
        <>
            <Menu
                position="top-start"
                offset={8}
                width={220}
                shadow="md"
                radius="md"
                withinPortal
                disabled={!canManage}
            >
                <Menu.Target>
                    <Button
                        aria-label="场景访问权限"
                        variant="subtle"
                        size="compact-xs"
                        disabled={switching || !canManage}
                        leftSection={<ScenePolicyBadge policy={effectivePolicy} />}
                    >
                        {meta.label}
                    </Button>
                </Menu.Target>

                <Menu.Dropdown>
                    <Menu.Label>切换访问权限</Menu.Label>
                    {POLICY_LIST.map(({ value, meta: itemMeta }) => (
                        <Menu.Item
                            key={value}
                            leftSection={<ScenePolicyBadge policy={value} />}
                            rightSection={
                                value === effectivePolicy ? (
                                    <RiCheckLine size={14} color="var(--mantine-color-text)" />
                                ) : null
                            }
                            disabled={switching || !canManage}
                            onClick={() => handleSelectPolicy(value)}
                        >
                            <Text size="sm" fw={value === effectivePolicy ? 600 : 400}>
                                {itemMeta.label}
                            </Text>
                        </Menu.Item>
                    ))}

                    {effectivePolicy === 'auth' && (
                        <>
                            <Menu.Divider />
                            <Menu.Item
                                leftSection={
                                    <ThemeIcon size="xs" variant="transparent">
                                        <RiShareLine size={10} color="var(--ti-color)" />
                                    </ThemeIcon>
                                }
                                onClick={handleOpenInvite}
                            >
                                <Text size="sm">授权码管理</Text>
                            </Menu.Item>
                        </>
                    )}
                </Menu.Dropdown>
            </Menu>

            {/* 授权码管理弹窗：授权码与已授权用户 */}
            <Modal
                opened={inviteOpened}
                onClose={handleCloseInvite}
                centered
                size={760}
                padding="lg"
                radius="md"
                title={
                    <Group gap="xs">
                        <ThemeIcon size="sm" variant="transparent">
                            <RiShareLine size={12} color="var(--ti-color)" />
                        </ThemeIcon>
                        <Stack gap={0}>
                            <Text fw={600} size="sm">
                                授权码管理
                            </Text>
                            {sceneName && (
                                <Text size="xs" c="dimmed" lineClamp={1}>
                                    {sceneName}
                                </Text>
                            )}
                        </Stack>
                    </Group>
                }
            >
                <Stack gap="md">
                    <Text size="xs" c="dimmed">
                        生成授权码发给受邀用户，并控制每位用户能否保存本场景的配置。
                    </Text>

                    {/* 授权码管理 */}
                    <Card withBorder padding="md" radius="md" style={{ boxShadow: 'none' }}>
                        <Group justify="space-between" mb="md">
                            <Stack gap={0}>
                                <Text fw={500} size="sm">
                                    授权码列表
                                </Text>
                                <Text size="xs" c="dimmed">
                                    把授权码链接发给受邀用户，对方登录并确认加入后即可访问本场景
                                </Text>
                            </Stack>
                            <Button
                                size="xs"
                                leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                                onClick={openInviteModal}
                                disabled={!sceneId || !canManage}
                            >
                                生成授权码
                            </Button>
                        </Group>

                        {inviteData.inviteCodeList.length > 0 ? (
                            <Table.ScrollContainer minWidth={560}>
                                <Table>
                                    <Table.Thead>
                                        <Table.Tr>
                                            <Table.Th>授权码</Table.Th>
                                            <Table.Th>过期时间</Table.Th>
                                            <Table.Th>剩余次数</Table.Th>
                                            <Table.Th>编辑保存</Table.Th>
                                            <Table.Th w={48} />
                                        </Table.Tr>
                                    </Table.Thead>
                                    <Table.Tbody>
                                        {inviteData.inviteCodeList.map((code) => (
                                            <Table.Tr key={code.inviteCode}>
                                                <Table.Td>
                                                    <Group gap="xs" wrap="nowrap">
                                                        <Text size="sm" ff="monospace">
                                                            {code.inviteCode}
                                                        </Text>
                                                        <ActionIcon
                                                            size="xs"
                                                            variant="subtle"
                                                            title="复制授权码"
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
                                                        disabled={!canManage}
                                                        onClick={() =>
                                                            handleDeleteInviteCode(code.inviteCode)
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
                            </Table.ScrollContainer>
                        ) : (
                            <Text size="sm" c="dimmed" ta="center" py="md">
                                {inviteLoading ? '加载中…' : '暂无授权码'}
                            </Text>
                        )}
                    </Card>

                    {/* 用户列表 */}
                    <Card withBorder padding="md" radius="md" style={{ boxShadow: 'none' }}>
                        <Text fw={500} size="sm" mb={4}>
                            已授权用户
                        </Text>
                        <Text size="xs" c="dimmed" mb="md">
                            开关控制该用户能否保存本场景的配置；关闭后仍可编辑和查看，但无法保存。管理员与超级管理员始终可保存。
                        </Text>

                        {inviteData.userList.length > 0 ? (
                            <Table.ScrollContainer minWidth={560}>
                                <Table>
                                    <Table.Thead>
                                        <Table.Tr>
                                            <Table.Th>用户</Table.Th>
                                            <Table.Th>授权码</Table.Th>
                                            <Table.Th>加入时间</Table.Th>
                                            <Table.Th>编辑保存</Table.Th>
                                            <Table.Th w={48} />
                                        </Table.Tr>
                                    </Table.Thead>
                                    <Table.Tbody>
                                        {inviteData.userList.map((user) => {
                                            const detail = user.user
                                            return (
                                                <Table.Tr key={getInviteUserKey(user)}>
                                                    <Table.Td>
                                                        <Group gap="sm" wrap="nowrap">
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
                                                                    !canManage ||
                                                                    permissionUpdatingUser ===
                                                                        getInviteUserKey(user)
                                                                }
                                                                onChange={(event) =>
                                                                    handleToggleUserEditPermission(
                                                                        user,
                                                                        event.currentTarget.checked,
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
                                                            disabled={!canManage}
                                                            onClick={() => handleDeleteUser(user)}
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
                            </Table.ScrollContainer>
                        ) : (
                            <Text size="sm" c="dimmed" ta="center" py="md">
                                {inviteLoading ? '加载中…' : '暂无授权用户'}
                            </Text>
                        )}
                    </Card>
                </Stack>
            </Modal>

            {/* 生成授权码弹窗 */}
            <Modal
                opened={inviteModalOpened}
                onClose={closeInviteModal}
                centered
                title="生成授权码"
                size="sm"
            >
                <Stack gap="md">
                    <NumberInput
                        label="有效期（天）"
                        description="授权码的有效期，不填表示永不过期"
                        value={inviteForm.day}
                        onChange={(value) => setInviteForm({ ...inviteForm, day: value as number })}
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
                            setInviteForm({ ...inviteForm, canEdit: event.currentTarget.checked })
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
        </>
    )
}
