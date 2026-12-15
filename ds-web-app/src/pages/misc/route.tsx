import {Tabs} from '@mantine/core'
import {RiMessageAi3Line, RiUserLine, RiVerifiedBadgeLine} from '@remixicon/react'
import {UserPage} from './components/users'
import {type OAuthConfig, OAuthPage} from './components/oauth'
import {AiPage} from './components/ai'
import {configApis} from '@/api/config'
import {useLoaderData} from 'react-router'
import {getOAuthPlatformConfig} from '@/utils/oauth'

export async function miscClientLoader() {
    const oauthConfig = await configApis.getConfig<OAuthConfig>('oauth')
    return { oauthConfig }
}

export function MiscPage() {
    const { oauthConfig } = useLoaderData<typeof miscClientLoader>()
    return (
        <Tabs defaultValue="users">
            <Tabs.List>
                <Tabs.Tab value="users" leftSection={<RiUserLine size={12} />}>
                    用户管理
                </Tabs.Tab>
                <Tabs.Tab
                    value="oauth"
                    leftSection={
                        getOAuthPlatformConfig(oauthConfig?.platform).icon || (
                            <RiVerifiedBadgeLine size={12} />
                        )
                    }
                >
                    OAuth认证
                </Tabs.Tab>
                <Tabs.Tab value="ai" leftSection={<RiMessageAi3Line size={12} />}>
                    AI配置
                </Tabs.Tab>
            </Tabs.List>

            <Tabs.Panel value="users">
                <UserPage />
            </Tabs.Panel>

            <Tabs.Panel value="oauth">
                <OAuthPage />
            </Tabs.Panel>

            <Tabs.Panel value="ai">
                <AiPage />
            </Tabs.Panel>
        </Tabs>
    )
}
