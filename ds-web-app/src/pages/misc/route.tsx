import { Tabs } from '@mantine/core'
import { RiMessageAi3Line, RiUserLine, RiVerifiedBadgeLine } from '@remixicon/react'
import { UserPage } from './components/users'
import { OAuthPage } from './components/oauth'
import { AiPage } from './components/ai'

export function MiscPage() {
    return (
        <Tabs defaultValue="users">
            <Tabs.List>
                <Tabs.Tab value="users" leftSection={<RiUserLine size={12} />}>
                    用户管理
                </Tabs.Tab>
                <Tabs.Tab value="oauth" leftSection={<RiVerifiedBadgeLine size={12} />}>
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
