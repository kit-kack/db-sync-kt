import { RiGiteeFill, RiGithubFill, RiGitlabFill } from '@remixicon/react'

export function getOAuthPlatformConfig(platformName: string, size: number = 20) {
    console.log('xxx', platformName.toLowerCase())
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
