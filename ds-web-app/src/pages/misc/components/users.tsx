import { usersApis } from '@/api/users'
import { loginApis } from '@/api/login'
import type { User } from '@/store/user'
import { isLocalOAuthPlatform, resolveOAuthPlatformDisplay } from '@/utils/oauth'
import { APP_URL } from '@/utils/init-axios'
import {
    ActionIcon,
    Badge,
    Button,
    Card,
    Container,
    Group,
    Menu,
    Modal,
    PasswordInput,
    Select,
    Stack,
    Table,
    Text,
    TextInput,
    Title,
} from '@mantine/core'
import { modals } from '@mantine/modals'
import { useForm } from '@mantine/form'
import { notifications } from '@mantine/notifications'
import {
    RiAddLine,
    RiMore2Line,
    RiShieldUserLine,
    RiUserForbidLine,
    RiUserLine,
} from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useEffect, useState } from 'react'
import { UserAvatar } from '@/components/UserAvatar'
// 角色配置
const ROLE_CONFIG = {
    admin: {
        label: '管理员',
        color: 'blue',
        icon: <RiShieldUserLine size={14} color="var(--mantine-color-text)" />,
    },
    user: {
        label: '普通用户',
        color: 'green',
        icon: <RiUserLine size={14} color="var(--mantine-color-text)" />,
    },
    disabled: {
        label: '已禁用',
        color: 'red',
        icon: <RiUserForbidLine size={14} color="var(--mantine-color-text)" />,
    },
} as const

// 创建用户表单
function CreateUserModal({
    opened,
    onClose,
    onSuccess,
}: {
    opened: boolean
    onClose: () => void
    onSuccess: () => void
}) {
    const form = useForm({
        initialValues: {
            username: '',
            realname: '',
            password: '123456',
            role: 'user',
        },
        validate: {
            username: (value) => (!value ? '请输入用户名' : null),
            realname: (value) => (!value ? '请输入真实姓名' : null),
            password: (value) =>
                !value ? '请输入初始密码' : value.length < 6 ? '初始密码至少6位' : null,
        },
    })

    const { loading, run: createUser } = useRequest(
        async (values: typeof form.values) => {
            await usersApis.createUser(values)
        },
        {
            manual: true,
            onSuccess: () => {
                notifications.show({
                    title: '创建成功',
                    message: '用户创建成功',
                })
                form.reset()
                onClose()
                onSuccess()
            },
            onError: (error) => {
                notifications.show({
                    title: '创建失败',
                    message: error.message,
                    color: 'red',
                })
            },
        },
    )

    const handleSubmit = form.onSubmit((values) => {
        createUser(values)
    })

    return (
        <Modal opened={opened} onClose={onClose} title="创建用户" centered>
            <form onSubmit={handleSubmit}>
                <Stack gap="md">
                    <TextInput
                        label="用户名"
                        placeholder="请输入用户名"
                        required
                        {...form.getInputProps('username')}
                    />
                    <TextInput
                        label="真实姓名"
                        placeholder="请输入真实姓名"
                        required
                        {...form.getInputProps('realname')}
                    />
                    <PasswordInput
                        label="初始密码"
                        placeholder="请输入初始密码"
                        required
                        {...form.getInputProps('password')}
                    />
                    <Select
                        label="角色"
                        data={[
                            { value: 'user', label: '普通用户' },
                            { value: 'admin', label: '管理员' },
                        ]}
                        {...form.getInputProps('role')}
                    />
                    <Group justify="flex-end" mt="md">
                        <Button variant="outline" onClick={onClose}>
                            取消
                        </Button>
                        <Button type="submit" loading={loading}>
                            创建
                        </Button>
                    </Group>
                </Stack>
            </form>
        </Modal>
    )
}

// 修改用户表单
function EditUserModal({
    user,
    opened,
    onClose,
    onSuccess,
}: {
    user: User
    opened: boolean
    onClose: () => void
    onSuccess: () => void
}) {
    const form = useForm({
        initialValues: {
            realname: '',
            password: '',
        },
        validate: {
            realname: (value) => (!value ? '请输入真实姓名' : null),
            password: (value) => (value && value.length < 6 ? '密码至少6位' : null),
        },
    })

    // 弹窗打开时填充当前值
    useEffect(() => {
        if (opened) {
            form.setValues({ realname: user.realname || '', password: '' })
        }
    }, [opened, user])

    const { loading, run: editUser } = useRequest(
        async (values: typeof form.values) => {
            await usersApis.updateUser(user.username, values.realname, user.oauthPlatform)
        },
        {
            manual: true,
            onSuccess: () => {
                notifications.show({ title: '修改成功', message: '用户信息已更新' })
                onClose()
                onSuccess()
            },
            onError: (error) => {
                notifications.show({ title: '修改失败', message: error.message, color: 'red' })
            },
        },
    )

    const handleSubmit = form.onSubmit((values) => {
        editUser(values)
    })

    return (
        <Modal opened={opened} onClose={onClose} title="修改用户" centered>
            <form onSubmit={handleSubmit}>
                <Stack gap="md">
                    <TextInput label="用户名" value={user.username} disabled />
                    <TextInput
                        label="真实姓名"
                        placeholder="请输入真实姓名"
                        required
                        {...form.getInputProps('realname')}
                    />
                    <Group justify="flex-end" mt="md">
                        <Button variant="outline" onClick={onClose}>
                            取消
                        </Button>
                        <Button type="submit" loading={loading}>
                            保存
                        </Button>
                    </Group>
                </Stack>
            </form>
        </Modal>
    )
}

// 用户角色操作菜单
function UserRoleMenu({ user, onRoleChange }: { user: User; onRoleChange: () => void }) {
    const { loading, run: changeRole } = useRequest(
        async (newRole: string) => {
            await usersApis.changeRole(user.username, newRole, user.oauthPlatform)
        },
        {
            manual: true,
            onSuccess: () => {
                notifications.show({
                    title: '角色更新成功',
                    message: '用户角色已更新',
                })
                onRoleChange()
            },
        },
    )

    const currentRole = user.role || 'user'
    const availableRoles = Object.keys(ROLE_CONFIG).filter((role) => role !== currentRole)

    return (
        <Menu>
            <Menu.Target>
                <ActionIcon variant="subtle" size="xs" loading={loading}>
                    <RiMore2Line size={14} color="var(--badge-color)" />
                </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown>
                <Menu.Label>切换角色</Menu.Label>
                {availableRoles.map((role) => {
                    const config = ROLE_CONFIG[role as keyof typeof ROLE_CONFIG]
                    return (
                        <Menu.Item
                            key={role}
                            leftSection={config.icon}
                            onClick={() => changeRole(role)}
                        >
                            {config.label}
                        </Menu.Item>
                    )
                })}
            </Menu.Dropdown>
        </Menu>
    )
}

// 重置密码表单
function ResetPasswordModal({
    user,
    opened,
    onClose,
}: {
    user: User
    opened: boolean
    onClose: () => void
}) {
    const form = useForm({
        initialValues: {
            password: '',
            confirmPassword: '',
        },
        validate: {
            password: (value) =>
                !value ? '请输入新密码' : value.length < 6 ? '新密码至少6位' : null,
            confirmPassword: (value, values) =>
                !value
                    ? '请再次输入新密码'
                    : value !== values.password
                      ? '两次输入的密码不一致'
                      : null,
        },
    })

    useEffect(() => {
        if (opened) {
            form.reset()
        }
    }, [opened])

    const { loading, run: resetPassword } = useRequest(
        async (values: typeof form.values) => {
            await usersApis.resetPassword(user.username, values.password, user.oauthPlatform)
        },
        {
            manual: true,
            onSuccess: () => {
                notifications.show({
                    title: '重置成功',
                    message: `用户 ${user.realname || user.username} 的密码已重置`,
                })
                form.reset()
                onClose()
            },
            onError: (error) => {
                notifications.show({ title: '重置失败', message: error.message, color: 'red' })
            },
        },
    )

    const handleSubmit = form.onSubmit((values) => {
        resetPassword(values)
    })

    return (
        <Modal opened={opened} onClose={onClose} title="重置密码" centered>
            <form onSubmit={handleSubmit}>
                <Stack gap="md">
                    <TextInput label="用户名" value={user.username} disabled />
                    <TextInput
                        label="新密码"
                        placeholder="请输入新密码（至少6位）"
                        required
                        {...form.getInputProps('password')}
                    />
                    <TextInput
                        label="确认新密码"
                        placeholder="请再次输入新密码"
                        required
                        {...form.getInputProps('confirmPassword')}
                    />
                    <Group justify="flex-end" mt="md">
                        <Button variant="outline" onClick={onClose}>
                            取消
                        </Button>
                        <Button type="submit" loading={loading}>
                            重置
                        </Button>
                    </Group>
                </Stack>
            </form>
        </Modal>
    )
}
export function UserPage() {
    const [createModalOpened, setCreateModalOpened] = useState(false)
    const [editUser, setEditUser] = useState<User | null>(null)
    const [editModalOpened, setEditModalOpened] = useState(false)
    const [resetUser, setResetUser] = useState<User | null>(null)
    const [resetModalOpened, setResetModalOpened] = useState(false)

    // 2. 定义手动刷新函数
    const {
        run: refresh,
        data: users,
        loading,
    } = useRequest(async () => {
        return await usersApis.getList()
    })

    const { data: oauthPlatformCatalog = [] } = useRequest(async () => {
        return await loginApis.getOAuthPlatformCatalog()
    })

    // const {
    //     data: users,
    //     loading,
    //     refresh,
    // } = useRequest(async () => {
    //     return await usersApis.getList()
    // })

    // 打开修改用户弹窗
    const handleEditUser = (user: User) => {
        setEditUser(user)
        setEditModalOpened(true)
    }

    // 打开重置密码弹窗
    const handleResetPassword = (user: User) => {
        setResetUser(user)
        setResetModalOpened(true)
    }

    // 删除用户确认弹窗
    const handleDeleteUser = (user: User) => {
        modals.openConfirmModal({
            title: '删除用户',
            children: (
                <Text size="sm">
                    确定要删除用户 <strong>{user.realname || user.username}</strong>{' '}
                    吗？此操作不可撤销。
                </Text>
            ),
            labels: { confirm: '删除', cancel: '取消' },
            confirmProps: { color: 'red' },
            onConfirm: () => deleteUser(user),
        })
    }

    // 删除用户请求
    const { loading: deleteLoading, run: deleteUser } = useRequest(
        async (user: User) => {
            await usersApis.delete(user.username, user.oauthPlatform)
        },
        {
            manual: true,
            onSuccess: () => {
                notifications.show({
                    title: '删除成功',
                    message: '用户已删除',
                })
                refresh()
            },
        },
    )

    const rows = users?.map((user) => {
        const roleConfig = ROLE_CONFIG[user.role as keyof typeof ROLE_CONFIG] || ROLE_CONFIG.user

        const config = resolveOAuthPlatformDisplay(
            user.oauthPlatform,
            oauthPlatformCatalog,
            20,
            (iconId) => `${APP_URL}/api/resource/preview/${iconId}`,
        )

        return (
            <Table.Tr
                key={`${user.username}:${isLocalOAuthPlatform(user.oauthPlatform) ? 'local' : user.oauthPlatform}`}
            >
                <Table.Td>
                    <Group gap="sm">
                        <UserAvatar avatarUrl={user.avatarUrl} size="sm" radius="xl" />
                        <div>
                            <Text fw={500} size="sm">
                                {user.realname || user.username}
                            </Text>
                            <Text size="xs" c="dimmed">
                                @{user.username}
                            </Text>
                        </div>
                    </Group>
                </Table.Td>
                <Table.Td>
                    <Group gap={4}>
                        {config.icon}
                        <Text size="xs" fw={500}>
                            {config.displayName}登录
                        </Text>
                    </Group>
                </Table.Td>
                <Table.Td>
                    <Group gap="xs">
                        <Badge
                            size="sm"
                            rightSection={<UserRoleMenu user={user} onRoleChange={refresh} />}
                        >
                            {roleConfig.label}
                        </Badge>
                    </Group>
                </Table.Td>
                <Table.Td>
                    <Group gap={0}>
                        {!isLocalOAuthPlatform(user.oauthPlatform) ? (
                            <Text size="xs" c="dimmed" px="xs">
                                只支持禁用
                            </Text>
                        ) : (
                            <>
                                <Button variant="subtle" onClick={() => handleEditUser(user)}>
                                    修改
                                </Button>
                                <Button variant="subtle" onClick={() => handleResetPassword(user)}>
                                    重置密码
                                </Button>
                                <Button
                                    variant="subtle"
                                    color="red"
                                    loading={deleteLoading}
                                    onClick={() => handleDeleteUser(user)}
                                >
                                    删除
                                </Button>
                            </>
                        )}
                    </Group>
                </Table.Td>
            </Table.Tr>
        )
    })

    return (
        <Container py="xl">
            <Stack gap="lg">
                {/* 页面标题 */}
                <Group justify="space-between">
                    <Title order={3}>用户管理</Title>
                    <Button
                        leftSection={<RiAddLine size={16} color="var(--button-color)" />}
                        onClick={() => setCreateModalOpened(true)}
                    >
                        新建本地用户
                    </Button>
                </Group>

                {/* 用户表格 */}
                <Card shadow="sm" padding="lg" radius="md" withBorder className="w-full!">
                    <Table.ScrollContainer minWidth={700}>
                        <Table verticalSpacing="sm" highlightOnHover>
                            <Table.Thead>
                                <Table.Tr>
                                    <Table.Th>用户信息</Table.Th>
                                    <Table.Th>登录方式</Table.Th>
                                    <Table.Th>角色</Table.Th>
                                    <Table.Th>操作</Table.Th>
                                </Table.Tr>
                            </Table.Thead>
                            <Table.Tbody>
                                {loading ? (
                                    <Table.Tr>
                                        <Table.Td colSpan={3}>
                                            <Text ta="center" c="dimmed" py="xl">
                                                加载中...
                                            </Text>
                                        </Table.Td>
                                    </Table.Tr>
                                ) : rows && rows.length > 0 ? (
                                    rows
                                ) : (
                                    <Table.Tr>
                                        <Table.Td colSpan={3}>
                                            <Text ta="center" c="dimmed" py="xl">
                                                暂无用户数据
                                            </Text>
                                        </Table.Td>
                                    </Table.Tr>
                                )}
                            </Table.Tbody>
                        </Table>
                    </Table.ScrollContainer>
                </Card>

                {/* 统计信息 */}
                {users && users.length > 0 && (
                    <Group justify="center">
                        <Text size="sm" c="dimmed">
                            共 {users.length} 个用户
                        </Text>
                    </Group>
                )}
            </Stack>

            {/* 创建用户弹窗 */}
            <CreateUserModal
                opened={createModalOpened}
                onClose={() => setCreateModalOpened(false)}
                onSuccess={refresh}
            />

            {/* 修改用户弹窗 */}
            {editUser && (
                <EditUserModal
                    user={editUser}
                    opened={editModalOpened}
                    onClose={() => setEditModalOpened(false)}
                    onSuccess={refresh}
                />
            )}

            {/* 重置密码弹窗 */}
            {resetUser && (
                <ResetPasswordModal
                    user={resetUser}
                    opened={resetModalOpened}
                    onClose={() => setResetModalOpened(false)}
                />
            )}
        </Container>
    )
}
