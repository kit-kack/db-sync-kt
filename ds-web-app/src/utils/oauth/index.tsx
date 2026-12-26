import { RiGiteeFill, RiGithubFill, RiGitlabFill, RiInstanceLine } from '@remixicon/react'

export function getOAuthPlatformConfig(
    platformName: string,
    size: number = 20,
    iconUrl?: string | null,
) {
    const defaultIcon = <RiInstanceLine size={size} color="var(--mantine-color-dimmed)" />
    if (!platformName) {
        return {
            icon: defaultIcon,
            displayName: '',
        }
    }
    const lowerName = platformName.toLowerCase()
    const displayName =
        lowerName === 'github'
            ? 'GitHub'
            : lowerName === 'gitlab'
              ? 'GitLab'
              : lowerName === 'gitee'
                ? 'Gitee'
                : platformName
    if (iconUrl) {
        return {
            icon: (
                <img
                    src={iconUrl}
                    width={size}
                    height={size}
                    alt=""
                    style={{ objectFit: 'contain', borderRadius: 4 }}
                />
            ),
            displayName,
        }
    }
    if (lowerName === '本地') {
        return {
            icon: null,
            displayName,
        }
    }
    switch (lowerName) {
        case 'github':
            return {
                icon: <RiGithubFill size={size} color="#24292e" />,
                displayName,
            }
        case 'gitlab':
            return {
                icon: <RiGitlabFill size={size} color="#fc6d26" />,
                displayName,
            }
        case 'gitee':
            return {
                icon: <RiGiteeFill size={size} color="#c71d23" />,
                displayName,
            }
        default:
            return {
                icon: defaultIcon,
                displayName,
            }
    }
}

export interface OAuthPlatformCatalogItem {
    id: string
    platform: string
    iconId?: string | null
}

export function isLocalOAuthPlatform(oauthPlatform?: string | null): boolean {
    const key = oauthPlatform?.trim()
    return !key || key.toLowerCase() === 'local'
}

/**
 * 解析用户登录方式展示信息：oauthPlatform 可能存的是平台配置 ID（新数据），
 * 也可能是历史数据里的平台名称，统一优先按 ID 匹配，再回退按名称匹配。
 */
export function resolveOAuthPlatformDisplay(
    oauthPlatform: string | null | undefined,
    catalog: OAuthPlatformCatalogItem[],
    size: number = 20,
    resolveIconUrl?: (iconId: string) => string,
) {
    const key = oauthPlatform?.trim()
    if (isLocalOAuthPlatform(key)) {
        return getOAuthPlatformConfig('本地', size)
    }
    const matched =
        catalog.find((item) => item.id === key) ?? catalog.find((item) => item.platform === key)
    if (matched) {
        const iconUrl =
            matched.iconId && resolveIconUrl ? resolveIconUrl(matched.iconId) : undefined
        return getOAuthPlatformConfig(matched.platform, size, iconUrl)
    }
    return getOAuthPlatformConfig(key ?? '本地', size)
}

function getJoinUrl(url: string, suffix: string) {
    try {
        return new URL(suffix, url).href
        // eslint-disable-next-line @typescript-eslint/no-unused-vars
    } catch (_) {
        return null
    }
}

export function getOAuthPlatformWebApis(
    platformName: string,
    platformUrl: string,
): Record<'createOAuthApp' | 'listOAuthApps', string | null> | null {
    if (!platformName) {
        return null
    }

    switch (platformName.toLowerCase()) {
        case 'github':
            return {
                createOAuthApp: getJoinUrl(platformUrl, '/settings/applications/new'),
                listOAuthApps: getJoinUrl(platformUrl, '/settings/developers'),
            }
        case 'gitlab':
            return {
                createOAuthApp: getJoinUrl(platformUrl, '/-/profile/applications'),
                listOAuthApps: getJoinUrl(platformUrl, '/-/profile/applications'),
            }
        case 'gitee':
            return {
                createOAuthApp: getJoinUrl(platformUrl, '/oauth/applications/new'),
                listOAuthApps: getJoinUrl(platformUrl, '/oauth/applications'),
            }
        default:
            return null
    }
}

export interface OAuthPlatformPreset {
    platform: string
    defaultUrl: string
    authorizeUrl: string
    tokenUrl: string
    userInfoUrl: string
    scope: string
    userIdField: string
    usernameField: string
    realnameField: string
    avatarUrlField: string
}

function normalizePlatformUrl(url: string | undefined, defaultUrl: string) {
    let raw = (url || '').trim()
    if (!raw) {
        return defaultUrl
    }
    if (!/^https?:\/\//i.test(raw)) {
        raw = 'https://' + raw
    }
    try {
        new URL(raw)
        return raw.replace(/\/+$/, '')
    } catch (_) {
        return defaultUrl
    }
}

/**
 * 返回常见平台的默认 OAuth 配置，仅用于后台配置页快速填充表单。
 * 实际请求参数完全以保存后的后台配置为准。
 */
export function getOAuthPlatformPreset(
    platformName: string,
    platformUrl?: string,
): OAuthPlatformPreset | null {
    const name = (platformName || '').trim().toLowerCase()
    switch (name) {
        case 'github': {
            const base = normalizePlatformUrl(platformUrl, 'https://github.com')
            const isGithubCloud = (() => {
                try {
                    const host = new URL(base).hostname.toLowerCase()
                    return host === 'github.com' || host === 'www.github.com'
                } catch (_) {
                    return true
                }
            })()
            return {
                platform: 'github',
                defaultUrl: 'https://github.com',
                authorizeUrl: `${base}/login/oauth/authorize`,
                tokenUrl: `${base}/login/oauth/access_token`,
                userInfoUrl: isGithubCloud ? 'https://api.github.com/user' : `${base}/api/v3/user`,
                scope: 'read:user',
                userIdField: 'id',
                usernameField: 'login',
                realnameField: 'name',
                avatarUrlField: 'avatar_url',
            }
        }
        case 'gitlab': {
            const base = normalizePlatformUrl(platformUrl, 'https://gitlab.com')
            return {
                platform: 'gitlab',
                defaultUrl: 'https://gitlab.com',
                authorizeUrl: `${base}/oauth/authorize`,
                tokenUrl: `${base}/oauth/token`,
                userInfoUrl: `${base}/api/v4/user`,
                scope: 'read_user',
                userIdField: 'id',
                usernameField: 'username',
                realnameField: 'name',
                avatarUrlField: 'avatar_url',
            }
        }
        case 'gitee': {
            const base = normalizePlatformUrl(platformUrl, 'https://gitee.com')
            return {
                platform: 'gitee',
                defaultUrl: 'https://gitee.com',
                authorizeUrl: `${base}/oauth/authorize`,
                tokenUrl: `${base}/oauth/token`,
                userInfoUrl: `${base}/api/v5/user`,
                scope: 'user_info',
                userIdField: 'id',
                usernameField: 'login',
                realnameField: 'name',
                avatarUrlField: 'avatar_url',
            }
        }
        default:
            return null
    }
}
