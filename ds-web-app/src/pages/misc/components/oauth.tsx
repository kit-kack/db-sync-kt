import { configApis } from '@/api/config'
import { BACK_URL } from '@/utils/init-axios'
import { getOAuthPlatformConfig, getOAuthPlatformWebApis } from '@/utils/oauth'
import {
    ActionIcon,
    Anchor,
    Button,
    Container,
    Group,
    Menu,
    PasswordInput,
    Stack,
    Textarea,
    TextInput,
} from '@mantine/core'
import { useForm } from '@mantine/form'
import { notifications } from '@mantine/notifications'
import { useMount } from 'ahooks'
import { useMemo } from 'react'

export interface OAuthConfig {
    url: string
    platform: string
    clientId: string
    clientSecret: string
    callbackUrl: string
}

export function OAuthPage() {
    const form = useForm({
        initialValues: {
            callbackUrl: BACK_URL + '/api/oauth/callback',
        } as OAuthConfig,
    })

    useMount(() => {
        configApis.getConfig<OAuthConfig>('oauth').then((res) => {
            if (Object.keys(res).length > 0) {
                form.setValues(res)
            }
        })
    })

    const oauthWebApis = useMemo(
        () => getOAuthPlatformWebApis(form.values.platform, form.values.url),
        [form.values.platform, form.values.url],
    )

    const handleSubmit = form.onSubmit((values) => {
        if (!values.platform) {
            notifications.show({
                message: '请选择OAuth平台',
            })
            return
        }

        configApis
            .saveConfig({
                item: 'oauth',
                json: values,
            })
            .then(() => {
                notifications.show({
                    message: '保存成功',
                })
            })
    })

    return (
        <Container py="xl">
            <form onSubmit={handleSubmit}>
                <Stack gap="md">
                    <TextInput
                        inputWrapperOrder={['label', 'error', 'input', 'description']}
                        placeholder="请输入OAuth平台地址"
                        label="OAuth平台"
                        required
                        key={form.key('url')}
                        {...form.getInputProps('url')}
                        leftSection={
                            <Menu shadow="md" width={150}>
                                <Menu.Target>
                                    {(() => {
                                        const platformConfig = getOAuthPlatformConfig(
                                            form.values.platform,
                                        )
                                        return (
                                            <ActionIcon variant="subtle">
                                                {platformConfig.icon}
                                            </ActionIcon>
                                        )
                                    })()}
                                </Menu.Target>

                                <Menu.Dropdown>
                                    <Menu.Label>OAuth Platform</Menu.Label>
                                    {['github', 'gitlab', 'gitee'].map((platform) => {
                                        const config = getOAuthPlatformConfig(platform)
                                        return (
                                            <Menu.Item
                                                key={platform}
                                                leftSection={config.icon}
                                                onClick={() => {
                                                    form.setValues({
                                                        ...form.values,
                                                        platform: platform,
                                                    })
                                                }}
                                            >
                                                {config.displayName}
                                            </Menu.Item>
                                        )
                                    })}
                                </Menu.Dropdown>
                            </Menu>
                        }
                        description={
                            oauthWebApis && (
                                <Group>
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
                                </Group>
                            )
                        }
                    />
                    <PasswordInput
                        label="Client ID"
                        placeholder="请输入Client ID"
                        required
                        {...form.getInputProps('clientId')}
                    />
                    <PasswordInput
                        label="Client Secret"
                        placeholder="请输入Client Secret"
                        required
                        {...form.getInputProps('clientSecret')}
                    />

                    <Textarea
                        label="回调地址"
                        placeholder="请输入回调地址"
                        autosize
                        {...form.getInputProps('callbackUrl')}
                    />

                    <Group justify="flex-end" mt="md">
                        <Button type="submit">保存</Button>
                    </Group>
                </Stack>
            </form>
        </Container>
    )
}
