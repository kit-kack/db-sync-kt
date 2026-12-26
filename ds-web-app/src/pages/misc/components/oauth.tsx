import { configApis } from '@/api/config'
import { resourceApis } from '@/api/resource'
import { APP_URL, BACK_URL } from '@/utils/init-axios'
import {
    getOAuthPlatformConfig,
    getOAuthPlatformPreset,
    getOAuthPlatformWebApis,
} from '@/utils/oauth'
import {
    ActionIcon,
    Anchor,
    Box,
    Button,
    Collapse,
    Container,
    Divider,
    Group,
    Menu,
    Paper,
    PasswordInput,
    Select,
    SimpleGrid,
    Stack,
    Switch,
    Text,
    Textarea,
    TextInput,
    Tooltip,
    UnstyledButton,
} from '@mantine/core'
import { modals } from '@mantine/modals'
import { notifications } from '@mantine/notifications'
import { useMount } from 'ahooks'
import { useMemo, useRef, useState } from 'react'
import {
    RiAddLine,
    RiArrowDownSLine,
    RiDeleteBinLine,
    RiSave2Line,
    RiUploadLine,
} from '@remixicon/react'

export interface OAuthPlatformConfig {
    id: string
    platform: string
    enabled: boolean
    iconId: string
    url: string
    clientId: string
    clientSecret: string
    callbackUrl: string
    authorizeUrl: string
    tokenUrl: string
    userInfoUrl: string
    scope: string
    userIdField: string
    usernameField: string
    realnameField: string
    avatarUrlField: string
    tokenRequestMode: string
    tokenResponseField: string
    clientIdField: string
    clientSecretField: string
    redirectUriField: string
    codeField: string
    authorizeResponseType: string
}

export interface OAuthConfig {
    platforms: OAuthPlatformConfig[]
}

const USER_FIELD_DEFAULTS = {
    userIdField: 'id',
    usernameField: 'login',
    realnameField: 'name',
    avatarUrlField: 'avatar_url',
}

const PROTOCOL_FIELD_DEFAULTS = {
    tokenRequestMode: 'query',
    tokenResponseField: 'access_token',
    clientIdField: 'client_id',
    clientSecretField: 'client_secret',
    redirectUriField: 'redirect_uri',
    codeField: 'code',
    authorizeResponseType: 'code',
}

const DEFAULT_CALLBACK_URL = BACK_URL + '/api/oauth/callback'

function generatePlatformId() {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
        return crypto.randomUUID().replace(/-/g, '')
    }
    return `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 10)}`
}

function normalizeStoredPlatform(
    raw: Partial<OAuthPlatformConfig>,
    usedIds: Set<string>,
): OAuthPlatformConfig {
    const platform = raw.platform?.trim() ?? ''
    const url = raw.url?.trim() ?? ''
    const preset = getOAuthPlatformPreset(platform, url)
    let id = raw.id?.trim() ?? ''
    if (!id || usedIds.has(id)) {
        id = platform && !usedIds.has(platform) ? platform : generatePlatformId()
    }
    usedIds.add(id)
    return {
        id,
        platform,
        enabled: raw.enabled !== false,
        iconId: raw.iconId?.trim() ?? '',
        url,
        clientId: raw.clientId ?? '',
        clientSecret: raw.clientSecret ?? '',
        callbackUrl: raw.callbackUrl || DEFAULT_CALLBACK_URL,
        authorizeUrl: raw.authorizeUrl || preset?.authorizeUrl || '',
        tokenUrl: raw.tokenUrl || preset?.tokenUrl || '',
        userInfoUrl: raw.userInfoUrl || preset?.userInfoUrl || '',
        scope: raw.scope ?? preset?.scope ?? '',
        userIdField: raw.userIdField || preset?.userIdField || USER_FIELD_DEFAULTS.userIdField,
        usernameField:
            raw.usernameField || preset?.usernameField || USER_FIELD_DEFAULTS.usernameField,
        realnameField:
            raw.realnameField || preset?.realnameField || USER_FIELD_DEFAULTS.realnameField,
        avatarUrlField:
            raw.avatarUrlField || preset?.avatarUrlField || USER_FIELD_DEFAULTS.avatarUrlField,
        tokenRequestMode: raw.tokenRequestMode || PROTOCOL_FIELD_DEFAULTS.tokenRequestMode,
        tokenResponseField: raw.tokenResponseField || PROTOCOL_FIELD_DEFAULTS.tokenResponseField,
        clientIdField: raw.clientIdField || PROTOCOL_FIELD_DEFAULTS.clientIdField,
        clientSecretField: raw.clientSecretField || PROTOCOL_FIELD_DEFAULTS.clientSecretField,
        redirectUriField: raw.redirectUriField || PROTOCOL_FIELD_DEFAULTS.redirectUriField,
        codeField: raw.codeField || PROTOCOL_FIELD_DEFAULTS.codeField,
        authorizeResponseType:
            raw.authorizeResponseType ?? PROTOCOL_FIELD_DEFAULTS.authorizeResponseType,
    }
}

function createEmptyPlatform(usedIds: Set<string>, presetName?: string): OAuthPlatformConfig {
    const preset = presetName ? getOAuthPlatformPreset(presetName, '') : null
    let id = presetName && !usedIds.has(presetName) ? presetName : generatePlatformId()
    while (usedIds.has(id)) {
        id = generatePlatformId()
    }
    usedIds.add(id)
    return {
        id,
        platform: preset?.platform ?? '',
        enabled: true,
        iconId: '',
        url: preset?.defaultUrl ?? '',
        clientId: '',
        clientSecret: '',
        callbackUrl: DEFAULT_CALLBACK_URL,
        authorizeUrl: preset?.authorizeUrl ?? '',
        tokenUrl: preset?.tokenUrl ?? '',
        userInfoUrl: preset?.userInfoUrl ?? '',
        scope: preset?.scope ?? '',
        userIdField: preset?.userIdField ?? USER_FIELD_DEFAULTS.userIdField,
        usernameField: preset?.usernameField ?? USER_FIELD_DEFAULTS.usernameField,
        realnameField: preset?.realnameField ?? USER_FIELD_DEFAULTS.realnameField,
        avatarUrlField: preset?.avatarUrlField ?? USER_FIELD_DEFAULTS.avatarUrlField,
        ...PROTOCOL_FIELD_DEFAULTS,
    }
}

function normalizePlatformForSave(
    platform: OAuthPlatformConfig,
    index: number,
): { payload?: OAuthPlatformConfig; error?: string } {
    const label = platform.platform.trim() || `平台 ${index + 1}`
    const requiredFields: [keyof OAuthPlatformConfig, string][] = [
        ['platform', '请选择或填写OAuth平台标识'],
        ['authorizeUrl', '请填写授权地址'],
        ['tokenUrl', '请填写Token地址'],
        ['clientId', '请填写Client ID'],
        ['clientSecret', '请填写Client Secret'],
        ['callbackUrl', '请填写回调地址'],
    ]
    for (const [field, message] of requiredFields) {
        if (!String(platform[field] ?? '').trim()) {
            return { error: `${label}：${message}` }
        }
    }
    const id = platform.id.trim()
    if (!id) {
        return { error: `${label}：平台 ID 无效，请刷新页面后重试` }
    }
    return {
        payload: {
            id,
            platform: platform.platform.trim(),
            enabled: platform.enabled !== false,
            iconId: platform.iconId.trim(),
            url: platform.url.trim(),
            clientId: platform.clientId.trim(),
            clientSecret: platform.clientSecret.trim(),
            callbackUrl: platform.callbackUrl.trim(),
            authorizeUrl: platform.authorizeUrl.trim(),
            tokenUrl: platform.tokenUrl.trim(),
            userInfoUrl: platform.userInfoUrl.trim(),
            scope: platform.scope.trim(),
            tokenRequestMode: platform.tokenRequestMode || PROTOCOL_FIELD_DEFAULTS.tokenRequestMode,
            tokenResponseField: (
                platform.tokenResponseField || PROTOCOL_FIELD_DEFAULTS.tokenResponseField
            ).trim(),
            clientIdField: (platform.clientIdField || PROTOCOL_FIELD_DEFAULTS.clientIdField).trim(),
            clientSecretField: (
                platform.clientSecretField || PROTOCOL_FIELD_DEFAULTS.clientSecretField
            ).trim(),
            redirectUriField: (
                platform.redirectUriField || PROTOCOL_FIELD_DEFAULTS.redirectUriField
            ).trim(),
            codeField: (platform.codeField || PROTOCOL_FIELD_DEFAULTS.codeField).trim(),
            authorizeResponseType: platform.authorizeResponseType.trim(),
            userIdField: (platform.userIdField || USER_FIELD_DEFAULTS.userIdField).trim(),
            usernameField: (platform.usernameField || USER_FIELD_DEFAULTS.usernameField).trim(),
            realnameField: (platform.realnameField || USER_FIELD_DEFAULTS.realnameField).trim(),
            avatarUrlField: (platform.avatarUrlField || USER_FIELD_DEFAULTS.avatarUrlField).trim(),
        },
    }
}

function getPlatformFingerprint(platform: OAuthPlatformConfig) {
    return JSON.stringify({
        id: platform.id.trim(),
        platform: platform.platform.trim(),
        enabled: platform.enabled !== false,
        iconId: platform.iconId.trim(),
        url: platform.url.trim(),
        clientId: platform.clientId.trim(),
        clientSecret: platform.clientSecret.trim(),
        callbackUrl: platform.callbackUrl.trim(),
        authorizeUrl: platform.authorizeUrl.trim(),
        tokenUrl: platform.tokenUrl.trim(),
        userInfoUrl: platform.userInfoUrl.trim(),
        scope: platform.scope.trim(),
        tokenRequestMode: platform.tokenRequestMode || PROTOCOL_FIELD_DEFAULTS.tokenRequestMode,
        tokenResponseField: (
            platform.tokenResponseField || PROTOCOL_FIELD_DEFAULTS.tokenResponseField
        ).trim(),
        clientIdField: (platform.clientIdField || PROTOCOL_FIELD_DEFAULTS.clientIdField).trim(),
        clientSecretField: (
            platform.clientSecretField || PROTOCOL_FIELD_DEFAULTS.clientSecretField
        ).trim(),
        redirectUriField: (
            platform.redirectUriField || PROTOCOL_FIELD_DEFAULTS.redirectUriField
        ).trim(),
        codeField: (platform.codeField || PROTOCOL_FIELD_DEFAULTS.codeField).trim(),
        authorizeResponseType: platform.authorizeResponseType.trim(),
        userIdField: (platform.userIdField || USER_FIELD_DEFAULTS.userIdField).trim(),
        usernameField: (platform.usernameField || USER_FIELD_DEFAULTS.usernameField).trim(),
        realnameField: (platform.realnameField || USER_FIELD_DEFAULTS.realnameField).trim(),
        avatarUrlField: (platform.avatarUrlField || USER_FIELD_DEFAULTS.avatarUrlField).trim(),
    })
}

function PlatformIcon({
    platform,
    iconId,
    size = 24,
}: {
    platform: string
    iconId?: string
    size?: number
}) {
    const iconUrl = iconId ? `${APP_URL}/api/resource/preview/${iconId}` : undefined
    return <>{getOAuthPlatformConfig(platform, size, iconUrl).icon}</>
}

function OAuthPlatformEditor({
    platform,
    onChange,
}: {
    platform: OAuthPlatformConfig
    onChange: (patch: Partial<OAuthPlatformConfig>) => void
}) {
    const [uploading, setUploading] = useState(false)
    const iconInputRef = useRef<HTMLInputElement>(null)

    const oauthWebApis = useMemo(
        () => getOAuthPlatformWebApis(platform.platform, platform.url),
        [platform.platform, platform.url],
    )

    const applyPlatformPreset = (presetName: string) => {
        const currentPlatform = platform.platform?.trim().toLowerCase()
        const currentUrl = platform.url?.trim()
        // 切换平台时改用新平台的默认地址；同一平台（或尚未填写平台）时保留当前地址以支持自建平台
        const keepCurrentUrl =
            !!currentUrl && (!currentPlatform || currentPlatform === presetName.toLowerCase())
        const preset = getOAuthPlatformPreset(presetName, keepCurrentUrl ? currentUrl : '')
        if (!preset) {
            onChange({ platform: presetName })
            return
        }
        onChange({
            platform: preset.platform,
            url: keepCurrentUrl ? (currentUrl ?? '') : preset.defaultUrl,
            authorizeUrl: preset.authorizeUrl,
            tokenUrl: preset.tokenUrl,
            userInfoUrl: preset.userInfoUrl,
            scope: preset.scope,
            userIdField: preset.userIdField,
            usernameField: preset.usernameField,
            realnameField: preset.realnameField,
            avatarUrlField: preset.avatarUrlField,
            ...PROTOCOL_FIELD_DEFAULTS,
        })
    }

    const handleIconUpload = async (file: File | null) => {
        if (!file) {
            return
        }
        if (!file.type.startsWith('image/')) {
            notifications.show({ message: '请选择图片文件' })
            return
        }
        setUploading(true)
        try {
            const iconId = await resourceApis.upload(file, 'oauth-icon')
            onChange({ iconId })
            notifications.show({ message: '图标上传成功' })
        } finally {
            setUploading(false)
        }
    }

    return (
        <Stack gap="md">
            <TextInput
                inputWrapperOrder={['label', 'error', 'input', 'description']}
                placeholder="请输入或选择OAuth平台标识，如 github"
                label="OAuth平台标识"
                description="用于登录页展示与用户 OAuth 平台记录；点击左侧图标可选择平台预设、上传或移除图标"
                required
                value={platform.platform}
                onChange={(event) => onChange({ platform: event.currentTarget.value })}
                leftSection={
                    <Menu shadow="md" width={200}>
                        <Menu.Target>
                            <ActionIcon
                                variant="subtle"
                                aria-label="平台图标设置"
                                loading={uploading}
                            >
                                <PlatformIcon
                                    platform={platform.platform}
                                    iconId={platform.iconId}
                                    size={20}
                                />
                            </ActionIcon>
                        </Menu.Target>

                        <Menu.Dropdown>
                            <Menu.Label>平台预设</Menu.Label>
                            {['github', 'gitlab', 'gitee'].map((presetPlatform) => {
                                const config = getOAuthPlatformConfig(presetPlatform)
                                return (
                                    <Menu.Item
                                        key={presetPlatform}
                                        leftSection={config.icon}
                                        onClick={() => applyPlatformPreset(presetPlatform)}
                                    >
                                        {config.displayName}
                                    </Menu.Item>
                                )
                            })}
                            <Menu.Divider />
                            <Menu.Label>平台图标</Menu.Label>
                            <Menu.Item
                                leftSection={<RiUploadLine size={14} />}
                                onClick={() => iconInputRef.current?.click()}
                            >
                                {platform.iconId ? '更换图标' : '上传图标'}
                            </Menu.Item>
                            {platform.iconId && (
                                <Menu.Item
                                    color="red"
                                    leftSection={<RiDeleteBinLine size={14} />}
                                    onClick={() => onChange({ iconId: '' })}
                                >
                                    移除自定义图标
                                </Menu.Item>
                            )}
                        </Menu.Dropdown>
                    </Menu>
                }
            />
            <input
                ref={iconInputRef}
                type="file"
                accept="image/*"
                style={{ display: 'none' }}
                onChange={(event) => {
                    const file = event.currentTarget.files?.[0] ?? null
                    event.currentTarget.value = ''
                    void handleIconUpload(file)
                }}
            />
            <TextInput
                inputWrapperOrder={['label', 'error', 'input', 'description']}
                placeholder="请输入OAuth平台地址，如 https://github.com"
                label="OAuth平台地址"
                value={platform.url}
                onChange={(event) => onChange({ url: event.currentTarget.value })}
                description={
                    oauthWebApis && (
                        <span style={{ display: 'inline-flex', gap: 8 }}>
                            {oauthWebApis.listOAuthApps && (
                                <Anchor
                                    href={oauthWebApis.listOAuthApps}
                                    target="_blank"
                                    underline="hover"
                                    size="xs"
                                >
                                    选用OAuth应用
                                </Anchor>
                            )}
                            {oauthWebApis.createOAuthApp && (
                                <Anchor
                                    href={oauthWebApis.createOAuthApp}
                                    target="_blank"
                                    underline="hover"
                                    size="xs"
                                >
                                    创建OAuth应用
                                </Anchor>
                            )}
                        </span>
                    )
                }
            />
            <TextInput
                label="授权地址"
                placeholder="https://github.com/login/oauth/authorize"
                required
                value={platform.authorizeUrl}
                onChange={(event) => onChange({ authorizeUrl: event.currentTarget.value })}
            />
            <TextInput
                label="Token 地址"
                placeholder="https://github.com/login/oauth/access_token"
                required
                value={platform.tokenUrl}
                onChange={(event) => onChange({ tokenUrl: event.currentTarget.value })}
            />
            <TextInput
                label="用户信息地址"
                placeholder="https://api.github.com/user"
                description="留空则直接从 Token 响应中按字段路径读取用户信息"
                value={platform.userInfoUrl}
                onChange={(event) => onChange({ userInfoUrl: event.currentTarget.value })}
            />
            <TextInput
                label="授权范围 (scope)"
                placeholder="如 read:user，多个 scope 用空格分隔"
                value={platform.scope}
                onChange={(event) => onChange({ scope: event.currentTarget.value })}
            />
            <PasswordInput
                label="Client ID"
                placeholder="请输入Client ID"
                required
                value={platform.clientId}
                onChange={(event) => onChange({ clientId: event.currentTarget.value })}
            />
            <PasswordInput
                label="Client Secret"
                placeholder="请输入Client Secret"
                required
                value={platform.clientSecret}
                onChange={(event) => onChange({ clientSecret: event.currentTarget.value })}
            />

            <Textarea
                label="回调地址"
                placeholder="请输入回调地址"
                description="每行一个，按当前访问地址（host[:port]）匹配对应的回调地址"
                autosize
                value={platform.callbackUrl}
                onChange={(event) => onChange({ callbackUrl: event.currentTarget.value })}
            />

            <Divider label="协议参数" labelPosition="left" />
            <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="md" verticalSpacing="md">
                <Select
                    label="Token 请求方式"
                    description="标准 OAuth2 使用查询参数；JSON 请求体用于 appId/appSecret 类平台"
                    data={[
                        { value: 'query', label: '查询参数' },
                        { value: 'json', label: 'JSON 请求体' },
                    ]}
                    value={platform.tokenRequestMode}
                    onChange={(value) =>
                        onChange({
                            tokenRequestMode: value || PROTOCOL_FIELD_DEFAULTS.tokenRequestMode,
                        })
                    }
                />
                <TextInput
                    label="Token 字段路径"
                    placeholder="access_token"
                    description="支持嵌套路径，如 data.token"
                    value={platform.tokenResponseField}
                    onChange={(event) =>
                        onChange({ tokenResponseField: event.currentTarget.value })
                    }
                />
                <TextInput
                    label="响应类型 (response_type)"
                    placeholder="code"
                    description="留空则不传 response_type"
                    value={platform.authorizeResponseType}
                    onChange={(event) =>
                        onChange({ authorizeResponseType: event.currentTarget.value })
                    }
                />
                <TextInput
                    label="客户端ID参数名"
                    placeholder="client_id"
                    value={platform.clientIdField}
                    onChange={(event) => onChange({ clientIdField: event.currentTarget.value })}
                />
                <TextInput
                    label="客户端Secret参数名"
                    placeholder="client_secret"
                    value={platform.clientSecretField}
                    onChange={(event) => onChange({ clientSecretField: event.currentTarget.value })}
                />
                <TextInput
                    label="回调地址参数名"
                    placeholder="redirect_uri"
                    value={platform.redirectUriField}
                    onChange={(event) => onChange({ redirectUriField: event.currentTarget.value })}
                />
                <TextInput
                    label="授权码参数名"
                    placeholder="code"
                    value={platform.codeField}
                    onChange={(event) => onChange({ codeField: event.currentTarget.value })}
                />
            </SimpleGrid>

            <Divider label="用户信息字段映射" labelPosition="left" />
            <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="md" verticalSpacing="md">
                <TextInput
                    label="用户ID字段"
                    placeholder="id"
                    value={platform.userIdField}
                    onChange={(event) => onChange({ userIdField: event.currentTarget.value })}
                />
                <TextInput
                    label="用户名字段"
                    placeholder="login"
                    value={platform.usernameField}
                    onChange={(event) => onChange({ usernameField: event.currentTarget.value })}
                />
                <TextInput
                    label="昵称字段"
                    placeholder="name"
                    value={platform.realnameField}
                    onChange={(event) => onChange({ realnameField: event.currentTarget.value })}
                />
                <TextInput
                    label="头像地址字段"
                    placeholder="avatar_url"
                    value={platform.avatarUrlField}
                    onChange={(event) => onChange({ avatarUrlField: event.currentTarget.value })}
                />
            </SimpleGrid>
        </Stack>
    )
}

export function OAuthPage() {
    const [platforms, setPlatforms] = useState<OAuthPlatformConfig[]>([])
    const [persistedPlatforms, setPersistedPlatforms] = useState<OAuthPlatformConfig[]>([])
    const [openIds, setOpenIds] = useState<string[]>([])
    const [savingPlatformId, setSavingPlatformId] = useState<string | null>(null)

    useMount(() => {
        configApis
            .getConfig<Partial<OAuthConfig> & Partial<OAuthPlatformConfig>>('oauth')
            .then((res) => {
                const usedIds = new Set<string>()
                let loaded: OAuthPlatformConfig[] = []
                if (Array.isArray(res.platforms)) {
                    loaded = res.platforms.map((item) =>
                        normalizeStoredPlatform(item ?? {}, usedIds),
                    )
                } else if (res.platform || res.clientId || res.authorizeUrl) {
                    loaded = [normalizeStoredPlatform(res, usedIds)]
                }
                setPlatforms(loaded)
                setPersistedPlatforms(loaded)
            })
    })

    const updatePlatform = (id: string, patch: Partial<OAuthPlatformConfig>) => {
        setPlatforms((prev) => prev.map((item) => (item.id === id ? { ...item, ...patch } : item)))
    }

    const togglePlatform = (id: string) => {
        setOpenIds((prev) =>
            prev.includes(id) ? prev.filter((itemId) => itemId !== id) : [...prev, id],
        )
    }

    const addPlatform = () => {
        const usedIds = new Set(platforms.map((item) => item.id))
        setPlatforms((prev) => [...prev, createEmptyPlatform(usedIds)])
    }

    const removePlatform = async (id: string) => {
        const isPersisted = persistedPlatforms.some((item) => item.id === id)
        if (!isPersisted) {
            setPlatforms((prev) => prev.filter((item) => item.id !== id))
            setOpenIds((prev) => prev.filter((itemId) => itemId !== id))
            return
        }
        const remainingPersisted = persistedPlatforms.filter((item) => item.id !== id)
        setSavingPlatformId(id)
        try {
            await configApis.saveConfig({
                item: 'oauth',
                json: { platforms: remainingPersisted },
            })
            setPersistedPlatforms(remainingPersisted)
            setPlatforms((prev) => prev.filter((item) => item.id !== id))
            setOpenIds((prev) => prev.filter((itemId) => itemId !== id))
            notifications.show({ message: '删除成功' })
        } catch (error) {
            console.error(error)
        } finally {
            setSavingPlatformId(null)
        }
    }

    const confirmRemovePlatform = (id: string) => {
        const target = platforms.find((item) => item.id === id)
        if (!target) {
            return
        }
        modals.openConfirmModal({
            title: '删除OAuth平台',
            children: (
                <Text size="sm">
                    确定要删除 OAuth 平台 <strong>{target.platform.trim() || '未命名平台'}</strong>{' '}
                    吗？此操作不可撤销。
                </Text>
            ),
            labels: { confirm: '删除', cancel: '取消' },
            confirmProps: { color: 'red' },
            onConfirm: () => removePlatform(id),
        })
    }

    const savePlatform = async (id: string) => {
        const index = platforms.findIndex((item) => item.id === id)
        if (index < 0) {
            return
        }
        const { payload, error } = normalizePlatformForSave(platforms[index], index)
        if (!payload) {
            notifications.show({ message: error })
            return
        }
        const persistedById = new Map(persistedPlatforms.map((item) => [item.id, item]))
        const merged: OAuthPlatformConfig[] = []
        for (const item of platforms) {
            if (item.id === id) {
                merged.push(payload)
            } else {
                const saved = persistedById.get(item.id)
                if (saved) {
                    merged.push(saved)
                }
            }
        }

        setSavingPlatformId(id)
        try {
            await configApis.saveConfig({
                item: 'oauth',
                json: { platforms: merged },
            })
            setPersistedPlatforms(merged)
            setPlatforms((prev) => prev.map((item) => (item.id === id ? payload : item)))
            notifications.show({ message: '保存成功' })
        } catch (error) {
            console.error(error)
        } finally {
            setSavingPlatformId(null)
        }
    }

    return (
        <Container py="xl">
            <Stack gap="md">
                <Group justify="space-between" align="center">
                    <Text fw={600} size="md">
                        OAuth 平台配置
                    </Text>
                    <Button
                        type="button"
                        variant="light"
                        leftSection={<RiAddLine size={16} />}
                        onClick={addPlatform}
                    >
                        添加OAuth平台
                    </Button>
                </Group>

                {platforms.length === 0 && (
                    <Text c="dimmed" size="sm">
                        暂未配置 OAuth 平台，点击「添加OAuth平台」开始配置。
                    </Text>
                )}

                <Stack gap="sm">
                    {platforms.map((platform) => {
                        const expanded = openIds.includes(platform.id)
                        const saving = savingPlatformId === platform.id
                        const persisted = persistedPlatforms.find((item) => item.id === platform.id)
                        const dirty =
                            !persisted ||
                            getPlatformFingerprint(platform) !== getPlatformFingerprint(persisted)
                        return (
                            <Paper
                                key={platform.id}
                                withBorder
                                radius="md"
                                style={{ overflow: 'hidden' }}
                            >
                                <Group wrap="nowrap" gap={0} align="center">
                                    <UnstyledButton
                                        type="button"
                                        onClick={() => togglePlatform(platform.id)}
                                        aria-expanded={expanded}
                                        style={{ flex: 1, minWidth: 0 }}
                                        px="md"
                                        py="sm"
                                    >
                                        <Group wrap="nowrap" gap="sm">
                                            <PlatformIcon
                                                platform={platform.platform}
                                                iconId={platform.iconId}
                                                size={24}
                                            />
                                            <div
                                                style={{
                                                    flex: 1,
                                                    minWidth: 0,
                                                    textAlign: 'left',
                                                }}
                                            >
                                                <Text
                                                    fw={500}
                                                    truncate
                                                    c={
                                                        platform.enabled === false
                                                            ? 'dimmed'
                                                            : undefined
                                                    }
                                                >
                                                    {platform.platform.trim() || '未命名平台'}
                                                </Text>
                                                <Text size="xs" c="dimmed" truncate>
                                                    {platform.authorizeUrl || '未填写授权地址'}
                                                </Text>
                                            </div>
                                            <RiArrowDownSLine
                                                size={18}
                                                style={{
                                                    flexShrink: 0,
                                                    color: 'var(--mantine-color-dimmed)',
                                                    transform: expanded ? 'rotate(180deg)' : 'none',
                                                    transition: 'transform 150ms ease',
                                                }}
                                            />
                                        </Group>
                                    </UnstyledButton>
                                    <Group gap={6} pr="md" py="sm" wrap="nowrap">
                                        <Switch
                                            size="xs"
                                            label="启用"
                                            checked={platform.enabled !== false}
                                            onChange={(event) =>
                                                updatePlatform(platform.id, {
                                                    enabled: event.currentTarget.checked,
                                                })
                                            }
                                        />
                                        <Tooltip label="删除该平台">
                                            <ActionIcon
                                                type="button"
                                                variant="subtle"
                                                color="red"
                                                aria-label="删除该平台"
                                                loading={saving}
                                                onClick={() => confirmRemovePlatform(platform.id)}
                                            >
                                                <RiDeleteBinLine size={16} />
                                            </ActionIcon>
                                        </Tooltip>
                                        {dirty && (
                                            <Button
                                                type="button"
                                                size="xs"
                                                variant="light"
                                                leftSection={<RiSave2Line size={14} />}
                                                loading={saving}
                                                onClick={() => savePlatform(platform.id)}
                                            >
                                                保存
                                            </Button>
                                        )}
                                    </Group>
                                </Group>
                                <Collapse in={expanded}>
                                    <Divider />
                                    <Box p="md">
                                        <OAuthPlatformEditor
                                            platform={platform}
                                            onChange={(patch) => updatePlatform(platform.id, patch)}
                                        />
                                    </Box>
                                </Collapse>
                            </Paper>
                        )
                    })}
                </Stack>
            </Stack>
        </Container>
    )
}
