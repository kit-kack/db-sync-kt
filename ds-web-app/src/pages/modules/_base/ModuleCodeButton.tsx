import {ActionIcon, Autocomplete, Badge, Divider, Group, Menu, Text} from '@mantine/core'
import type {LookupConfig} from '../type'
import {RiBookMarkedLine, RiCodepenLine, RiHeartAdd2Line, RiSpaceShipLine} from '@remixicon/react'
import {Editor} from '@monaco-editor/react'
import {useAtomValue} from 'jotai'
import {$theme} from '@/store/ui'
import {type ModalConfirmOptionsOrProps, showConfirmModal, showModal} from '@/utils/showModal'
import {useMount, useRequest} from 'ahooks'
import {templateApis} from '@/api/template'
import {store} from '@/store'
import {$nowScene} from '@/store/scene'
import {useMemo, useState} from 'react'
import {notifications} from '@mantine/notifications'
import {getCurrentSceneIdAndModule} from '@/hooks/useGetSceneIdAndModule'
import {$isAdminMode} from '@/store/user'
import type {InternalLookupGroup} from '../all-groups'

/**
 * 代码实现Modal
 */
export function ModuleCodeEditModal(
    props: { item: LookupConfig } & ModalConfirmOptionsOrProps<void>,
) {
    const { sceneId, domain } = useMemo(() => {
        return getCurrentSceneIdAndModule()
    }, [props])
    const theme = useAtomValue($theme)
    const [conf, setConf] = useState<LookupConfig>(props.item as any)

    useMount(() => {
        templateApis
            .viewTemplate({
                sceneId: sceneId!,
                domain: domain!,
                ...props.item,
            })
            .then((res) => {
                setConf({
                    ...conf,
                    ...res,
                    language: (res.language || props.item.language || 'sql').toLowerCase(),
                })
            })
    })

    props.useConfirm(() => {
        return templateApis.saveTemplate({
            // @ts-ignore
            sceneId: sceneId!,
            domain: domain!,
            ...conf,
        })
    }, [conf])

    return (
        <Editor
            theme={theme === 'dark' ? 'vs-dark' : 'light'}
            value={conf.code}
            onChange={(value) => setConf({ ...conf, code: value || '' })}
            language={conf.language}
            height="50vh"
            width="100%"
        />
    )
}

export const DEFAULT_PROFILE = 'DEFAULT'

/**
 * 方案保存Modal
 */
export function ProfileSaveModal(
    props: ModalConfirmOptionsOrProps<void> & { initProfile: string },
) {
    const { sceneId, domain } = useMemo(() => {
        return getCurrentSceneIdAndModule()
    }, [props])
    const [profile, setProfile] = useState(
        props.initProfile == DEFAULT_PROFILE ? '' : props.initProfile,
    )
    const { data } = useRequest(async () => {
        return ((await templateApis.getModuleAllProfiles(domain!!)) || []).filter(
            (item) => item !== DEFAULT_PROFILE,
        )
    })

    props.useConfirm(async () => {
        const finalProfile = profile.trim()
        if (finalProfile === DEFAULT_PROFILE) {
            notifications.show({
                title: '校验方案名称',
                message: '方案名称不能为DEFAULT（内置默认方案，后续版本升级内容可能被覆盖）',
                color: 'orange',
            })
            return
        }
        if (profile === '') {
            notifications.show({
                title: '校验方案名称',
                message: '方案名称不能为空',
                color: 'orange',
            })
            return
        }

        await templateApis.saveAsProfile({
            sceneId: sceneId!,
            domain: domain!,
            templateProfileToAdd: finalProfile,
        })
    }, [profile, sceneId, domain])

    return <Autocomplete data={data || []} value={profile} onChange={setProfile} />
}

export function ModuleCodeButton({
    group,
    className,
}: {
    group: InternalLookupGroup<string>
    className?: string
}) {
    const isAdminMode = useAtomValue($isAdminMode)
    if (!isAdminMode) {
        return null
    }
    return (
        <Menu>
            <Menu.Target>
                <ActionIcon variant="subtle" className={className}>
                    <RiSpaceShipLine size={16} color="var(--ai-color)" />
                </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown>
                {group.readMe && (
                    <>
                        <Menu.Item
                            key="readMe"
                            leftSection={
                                <RiBookMarkedLine size={16} color="var(--mantine-color-text)" />
                            }
                            onClick={() => {
                                showModal(() => ({
                                    title: 'README',
                                    size: '40vw',
                                    children: group.readMe!!(),
                                }))
                            }}
                        >
                            README
                        </Menu.Item>
                        <Divider my="xs" />
                    </>
                )}
                {Object.values(group.lookups).map((item) => (
                    <Menu.Item
                        key={item.lookup}
                        leftSection={<RiCodepenLine size={16} color="var(--mantine-color-text)" />}
                        onClick={() => {
                            showConfirmModal((options) => ({
                                title: (
                                    <Group>
                                        <Text>
                                            {item.lookup} - {item.desc}
                                        </Text>
                                        <Badge>{item.language}</Badge>
                                    </Group>
                                ),
                                labels: { confirm: '保存', cancel: '取消' },
                                size: '40vw',
                                children: <ModuleCodeEditModal item={item} {...options} />,
                            }))
                        }}
                    >
                        {item.lookup + ' - ' + item.desc}
                    </Menu.Item>
                ))}
                <Menu.Item
                    leftSection={<RiHeartAdd2Line size={16} color="var(--mantine-color-text)" />}
                    onClick={() => {
                        const moduleList = store.get($nowScene).moduleList || []
                        const initProfile =
                            moduleList.find((item) => item.domain === group.group)?.profile || ''

                        showConfirmModal((options) => ({
                            title: '新建或覆盖方案',
                            size: '40vw',
                            children: <ProfileSaveModal {...options} initProfile={initProfile} />,
                        }))
                    }}
                >
                    保存方案
                </Menu.Item>
            </Menu.Dropdown>
        </Menu>
    )
}