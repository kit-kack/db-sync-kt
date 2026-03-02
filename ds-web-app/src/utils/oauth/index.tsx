import { RiGiteeFill, RiGithubFill, RiGitlabFill } from '@remixicon/react'

export function getOAuthPlatformConfig(platformName: string, size: number = 20) {
    if (!platformName) {
        return {
            icon: null,
            displayName: '',
        }
    }
    switch (platformName.toLowerCase()) {
        case 'github':
            return {
                icon: <RiGithubFill size={size} color="#24292e" />,
                displayName: 'GitHub',
            }
        case 'gitlab':
            return {
                icon: <RiGitlabFill size={size} color="#fc6d26" />,
                displayName: 'GitLab',
            }
        case 'gitee':
            return {
                icon: <RiGiteeFill size={size} color="#c71d23" />,
                displayName: 'Gitee',
            }
        default:
            return {
                icon: null,
                displayName: platformName,
            }
    }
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
