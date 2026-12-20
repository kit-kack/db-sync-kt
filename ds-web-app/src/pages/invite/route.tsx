import { inviteApis } from '@/api/invite'
import { AuthShell } from '@/components/AuthShell'
import { resolvePolicyMeta } from '@/components/scene-policy'
import { ALL_GROUPS } from '@/pages/modules/all-groups'
import { $user } from '@/store/user'
import { getTokenSync } from '@/utils/init-axios'
import { clearInviteFromSession, peekInviteFromSession } from '@/utils/invite'
import {
    Alert,
    Badge,
    Button,
    Group,
    Stack,
    Text,
    ThemeIcon,
    Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import {
    RiErrorWarningLine,
    RiFolderLine,
    RiLoginBoxLine,
    RiMailSendLine,
    RiUserLine,
} from '@remixicon/react'
import { useAtomValue } from 'jotai'
import { useState } from 'react'
import { redirect, useLoaderData, useNavigate } from 'react-router'

export async function inviteClientLoader() {
    if (!getTokenSync()) {
        throw redirect('/login')
    }
    const inviteCode = peekInviteFromSession()
    if (!inviteCode) {
        throw redirect('/dashboard')
    }
    try {
        const info = await inviteApis.getInviteInfo(inviteCode)
        return { inviteCode, info, error: null }
    } catch (error) {
        return {
            inviteCode,
            info: null,
            error: error instanceof Error ? error.message : '邀请信息加载失败',
        }
    }
}

export function InvitePage() {
    const { inviteCode, info, error } = useLoaderData<typeof inviteClientLoader>()
    const navigate = useNavigate()
    const currentUser = useAtomValue($user)
    const [joining, setJoining] = useState(false)
    const [joinError, setJoinError] = useState<string | null>(null)

    function handleCancel() {
        clearInviteFromSession()
        navigate('/dashboard', { replace: true })
    }

    async function handleJoin() {
        if (!info || joining) {
            return
        }
        setJoining(true)
        setJoinError(null)
        try {
            const newSceneId = await inviteApis.useInviteCode(inviteCode)
            clearInviteFromSession()
            const sceneId = newSceneId ?? info.sceneId
            notifications.show({
                title: newSceneId ? '加入成功' : '已有访问权限',
                message: newSceneId
                    ? `已加入场景「${info.sceneName || '未命名场景'}」`
                    : '你已被授权访问相关场景，该授权码不会被使用',
            })
            // 加入场景后默认进入通用同步模块
            navigate(`/s/${sceneId}/${ALL_GROUPS.GENERAL_SYNC.path}`, { replace: true })
        } catch (error) {
            setJoining(false)
            setJoinError(error instanceof Error ? error.message : '加入场景失败')
        }
    }

    if (!info) {
        return (
            <AuthShell>
                <Stack gap="md" align="flex-start" justify="center" className="h-full">
                    <ThemeIcon size={44} radius="xl" variant="light" color="red">
                        <RiErrorWarningLine size={22} />
                    </ThemeIcon>
                    <Title
                        order={2}
                        style={{
                            fontSize: 24,
                            lineHeight: 1.3,
                            letterSpacing: '-0.02em',
                        }}
                    >
                        邀请无法使用
                    </Title>
                    <Text size="sm" c="dimmed" lh={1.7}>
                        {error || '授权码无效'}
                    </Text>
                    <Button variant="default" radius="md" mt="sm" onClick={handleCancel}>
                        返回首页
                    </Button>
                </Stack>
            </AuthShell>
        )
    }

    const policyMeta = resolvePolicyMeta(info.policy ?? undefined)

    return (
        <AuthShell>
            <Group gap={8}>
                <ThemeIcon size={26} radius="xl" variant="light" color="teal">
                    <RiMailSendLine size={14} />
                </ThemeIcon>
                <Text size="sm" c="dimmed">
                    你被邀请加入以下场景
                </Text>
            </Group>

            <Stack gap={10} mt={20}>
                <Title
                    order={2}
                    style={{
                        fontSize: 28,
                        lineHeight: 1.25,
                        letterSpacing: '-0.02em',
                        fontWeight: 650,
                    }}
                >
                    {info.sceneName || '未命名场景'}
                </Title>
                <Group gap={8}>
                    {info.groupName && (
                        <span className="inline-flex items-center gap-1.5 rounded-md border border-(--mantine-color-default-border) px-2 py-0.5 text-xs text-(--mantine-color-dimmed)">
                            <RiFolderLine size={12} />
                            {info.groupName}
                        </span>
                    )}
                    <Badge variant="light" color={policyMeta.color} radius="sm" size="sm">
                        {policyMeta.label}
                    </Badge>
                </Group>
            </Stack>

            <div className="my-6 h-px w-full shrink-0 bg-(--mantine-color-default-border)" />

            {info.authorized && (
                <Alert color="blue" variant="light" radius="md" mt="md">
                    你已获得该场景的访问权限
                </Alert>
            )}
            {!info.valid && (
                <Alert
                    color="orange"
                    variant="light"
                    radius="md"
                    mt="md"
                    icon={<RiErrorWarningLine size={16} />}
                >
                    {info.invalidReason || '授权码已失效'}
                </Alert>
            )}
            {joinError && (
                <Alert
                    color="red"
                    variant="light"
                    radius="md"
                    mt="md"
                    icon={<RiErrorWarningLine size={16} />}
                >
                    {joinError}
                </Alert>
            )}

            <Stack gap="xs" mt="md">
                <Button
                    fullWidth
                    size="md"
                    radius="md"
                    loading={joining}
                    disabled={!info.valid}
                    onClick={handleJoin}
                    leftSection={<RiLoginBoxLine size={16} />}
                >
                    {info.authorized ? '进入场景' : '加入场景'}
                </Button>
                <Button
                    fullWidth
                    variant="subtle"
                    color="gray"
                    size="sm"
                    disabled={joining}
                    onClick={handleCancel}
                >
                    暂不加入
                </Button>
            </Stack>

            {currentUser?.username && (
                <Group gap={6} mt="auto" pt="lg">
                    <RiUserLine size={14} color="var(--mantine-color-dimmed)" />
                    <Text size="xs" c="dimmed">
                        当前账号：{currentUser.username}
                    </Text>
                </Group>
            )}
        </AuthShell>
    )
}
