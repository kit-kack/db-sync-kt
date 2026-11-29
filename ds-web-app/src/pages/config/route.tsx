import { sceneApis } from '@/api/scene'
import { $sceneId, type SceneInstance } from '@/store/scene'
import {
    AppShell,
    Autocomplete,
    Badge,
    Box,
    Button,
    Card,
    Group,
    Input,
    Menu,
    ScrollArea,
    SimpleGrid,
    Stack,
    Text,
    TextInput,
} from '@mantine/core'
import { type LoaderFunctionArgs, useLoaderData, useParams } from 'react-router'
import { useEffect, useState } from 'react'
import { useImmer } from 'use-immer'
import { notifications } from '@mantine/notifications'
import { ALL_GROUPS } from '../modules/all-groups'
import type { ModuleRootTemplate } from '../modules/type'
import { store } from '@/store'
import { useModuleNavigation } from '@/hooks/useModuleNavigation'

export async function sceneConfigClientLoader(loader: LoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    const [initData, scene] = await Promise.all([
        sceneApis.getInitData(),
        sceneId === 'new'
            ? Promise.resolve({ policy: 'draft' } as SceneInstance)
            : sceneApis.details(sceneId),
    ])

    scene.moduleList = scene.moduleList || []

    for (const template of initData.templateList) {
        const currentModule = scene.moduleList.find((item) => item.domain === template.domain)
        if (currentModule) {
            template.enabled = true
            template.profile = currentModule.profile
        } else {
            template.enabled = false
        }

        if (template.domain === ALL_GROUPS.GENERAL_SYNC.group) {
            template.enabled = true
            template.disabled = sceneId !== 'new'
        }
    }

    return {
        initData,
        scene,
    }
}

export function SceneConfigPage() {
    const { initData, scene } = useLoaderData<typeof sceneConfigClientLoader>()
    const { sceneId } = useParams()
    const [editingScene, setEditingScene] = useState(scene)
    const [templates, updateTemplates] = useImmer(initData.templateList)
    const { navigate, navigateToScene } = useModuleNavigation()

    // 从 initData 中提取分组选项
    const groupOptions = initData?.groupList || []

    useEffect(() => {
        setEditingScene({ ...scene, now: Date.now() })
        updateTemplates([...initData.templateList])
    }, [sceneId])

    // 处理模块选择
    const handleTemplateSelect = (
        templateDomain: string,
        event: React.MouseEvent<HTMLDivElement>,
    ) => {
        if (
            (event.target as HTMLElement).closest(
                '.template-profile-action,.template-profile-dropdown',
            )
        )
            return
        if (templateDomain === ALL_GROUPS.GENERAL_SYNC.group) return
        updateTemplates((draft) => {
            const template = draft.find(
                (item: ModuleRootTemplate) => item.domain === templateDomain,
            )
            if (template) {
                template.enabled = !template.enabled
            }
        })
    }

    // 处理模块切换profile
    const handleTemplateProfileSwitch = (templateDomain: string, profile: string) => {
        updateTemplates((draft) => {
            const template = draft.find(
                (item: ModuleRootTemplate) => item.domain === templateDomain,
            )
            if (template) {
                template.profile = profile
            }
        })
    }

    function handleClose() {
        const sceneId = store.get($sceneId)
        if (sceneId) {
            navigateToScene(sceneId, ALL_GROUPS.GENERAL_SYNC)
        } else {
            navigate('/', {
                replace: true,
            })
        }
    }

    async function handleSubmit() {
        // 校验名称
        if (!editingScene.name) {
            notifications.show({
                title: '保存失败',
                message: '场景名称不能为空',
                color: 'red',
            })
            return
        }
        const moduleList = templates.filter((mt) => mt.enabled)
        // @ts-ignore
        const sceneInstance = {
            ...editingScene,
            configuration: null,
            moduleList,
        } as SceneInstance

        const savedScene = await sceneApis.saveScene(sceneInstance)
        setEditingScene(savedScene)
        // revalidate data
        notifications.show({ title: '保存成功', message: '场景已保存' })
        navigate(`/config/${savedScene.id}`, {
            unstable_defaultShouldRevalidate: true,
            replace: true,
        })
    }

    return (
        <AppShell key={sceneId}>
            <AppShell.Main component={ScrollArea} my="md" px="md" pb="100px">
                <form className="space-y-6">
                    {/* 场景基本信息 */}
                    <Input.Wrapper label="场景配置" description="选择分组并输入场景名称">
                        <Group
                            gap={0}
                            className="border border-gray-300 rounded-md overflow-hidden"
                        >
                            <Autocomplete
                                placeholder="选择分组"
                                data={groupOptions}
                                key={'scene-group-' + sceneId + editingScene.now}
                                value={editingScene.groupName}
                                onChange={(value) =>
                                    setEditingScene({ ...editingScene, groupName: value })
                                }
                                className="shrink-0"
                                styles={{
                                    input: {
                                        border: 'none',
                                        borderRadius: 0,
                                        borderRight: '1px solid var(--mantine-color-gray-3)',
                                        minWidth: '150px',
                                        maxWidth: '200px',
                                    },
                                }}
                            />
                            <TextInput
                                placeholder="输入场景名称"
                                key={'scene-name-' + sceneId + editingScene.now}
                                value={editingScene.name}
                                onChange={(event) =>
                                    setEditingScene({
                                        ...editingScene,
                                        name: event.currentTarget.value,
                                    })
                                }
                                className="flex-1"
                                styles={{
                                    input: {
                                        border: 'none',
                                        borderRadius: 0,
                                    },
                                }}
                            />
                        </Group>
                    </Input.Wrapper>

                    <Box>
                        <Input.Wrapper label="选择模块">
                            <SimpleGrid
                                cols={{ base: 1, sm: 2, md: 3, lg: 4 }}
                                spacing="md"
                                mt="sm"
                            >
                                {templates.map((template) => (
                                    <ModuleCard
                                        key={template.domain}
                                        template={template}
                                        isSelected={template.enabled || false}
                                        onClick={(event: React.MouseEvent<HTMLDivElement>) =>
                                            handleTemplateSelect(template.domain, event)
                                        }
                                        onSwitchProfile={(profile) =>
                                            handleTemplateProfileSwitch(template.domain, profile)
                                        }
                                    />
                                ))}
                            </SimpleGrid>
                        </Input.Wrapper>
                    </Box>
                </form>
            </AppShell.Main>
            <AppShell.Footer p="md" className="border-t">
                <Group justify="flex-end">
                    <Button variant="outline" onClick={handleClose}>
                        关闭
                    </Button>
                    <Button onClick={handleSubmit}>保存</Button>
                </Group>
            </AppShell.Footer>
        </AppShell>
    )
}

// 模块卡片组件
function ModuleCard({
    template,
    isSelected,
    onClick,
    onSwitchProfile,
}: Readonly<{
    template: ModuleRootTemplate
    isSelected: boolean
    onClick: (e: React.MouseEvent<HTMLDivElement>) => void
    onSwitchProfile: (profile: string) => void
}>) {
    return (
        <Card
            shadow="sm"
            padding="md"
            radius="md"
            withBorder
            className={`cursor-pointer transition-all duration-200  ${
                isSelected
                    ? `${template.disabled ? '' : 'border-(--mantine-primary-color-filled)!'} bg-(--mantine-primary-color-light)! `
                    : ''
            } ${template.disabled ? '' : 'hover:border-gray-400! hover:bg-(--mantine-primary-color-light-hover)! hover:shadow-md!'}`}
            onClick={template.disabled ? void 0 : onClick}
        >
            <Stack gap="xs">
                <Group justify="space-between" align="flex-start">
                    <Text fw={500} size="sm" className="flex-1">
                        {template.name}
                    </Text>
                    {template.enabled && (
                        <Menu disabled={template.disabled}>
                            <Menu.Target>
                                <Badge
                                    size="xs"
                                    variant="light"
                                    color="green"
                                    className="template-profile-action"
                                >
                                    {template.profile}
                                </Badge>
                            </Menu.Target>
                            <Menu.Dropdown className="template-profile-dropdown">
                                <Menu.Label>切换预设</Menu.Label>
                                {template.logicProfileList?.map((profile, index) => (
                                    <Menu.Item key={index} onClick={() => onSwitchProfile(profile)}>
                                        {profile}
                                    </Menu.Item>
                                ))}
                            </Menu.Dropdown>
                        </Menu>
                    )}
                </Group>

                <Text size="xs" c="dimmed" lineClamp={2}>
                    {template.desc || '暂无描述'}
                </Text>

                {/* {template.logicProfileList && template.logicProfileList.length > 0 && (
                    <Group gap={4}>
                        {template.logicProfileList.slice(0, 3).map((profile, index) => (
                            <Badge key={index} size="xs" variant="dot" color="gray">
                                {profile}
                            </Badge>
                        ))}
                        {template.logicProfileList.length > 3 && (
                            <Text size="xs" c="dimmed">
                                +{template.logicProfileList.length - 3}
                            </Text>
                        )}
                    </Group>
                )} */}
            </Stack>
        </Card>
    )
}
