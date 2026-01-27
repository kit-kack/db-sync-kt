import { sceneApis } from '@/api/scene'
import { $bannerUi } from '@/store/ui'
import { AppShell, Center, Group, SegmentedControl, Text } from '@mantine/core'
import { RiArrowRightDoubleLine, RiCodeAiLine, RiEye2Line } from '@remixicon/react'
import { useMount, useTitle } from 'ahooks'
import { useSetAtom } from 'jotai'
import { type LoaderFunctionArgs, useLoaderData } from 'react-router'
import { DatabaseCard } from './database'
import { Editor } from '@monaco-editor/react'
import { BackgroundBeamsWithCollision } from '@/components/ui/background-beams-with-collision'
import { store } from '@/store'
import { $scene } from '@/store/scene'

export async function sceneClientLoader(loader: LoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    const scene = await sceneApis.details(sceneId)
    store.set($scene, scene)
    return { scene }
}

export function ScenePage() {
    const { scene } = useLoaderData<GetLoaderData<typeof sceneClientLoader>>()
    const setBannerUi = useSetAtom($bannerUi)

    useTitle(`[${scene.name}]数据库同步工具`)

    useMount(() => {
        setBannerUi(() => <div>Scene Page {scene.id}</div>)

        return () => setBannerUi(null)
    })

    return (
        <AppShell
            header={{ height: 60 }}
            aside={{ width: 300, breakpoint: 'md', collapsed: { desktop: false, mobile: true } }}
        >
            <AppShell.Header>
                <Center className="h-full w-full! relative">
                    <Group>
                        <DatabaseCard source="dev" />
                        <Text c="dimmed" size="xs">
                            <RiArrowRightDoubleLine />
                        </Text>

                        <DatabaseCard source="test" />
                    </Group>

                    <SegmentedControl
                        size="xs"
                        className="absolute! right-4"
                        data={[
                            {
                                value: 'preview',
                                label: <RiEye2Line size={16} />,
                            },
                            {
                                value: 'code',
                                label: <RiCodeAiLine size={16} />,
                            },
                        ]}
                    />
                </Center>
            </AppShell.Header>
            <AppShell.Main className="p-0! px-0! py-0! min-h-[unset]! ">
                <BackgroundBeamsWithCollision className="h-[calc(100vh-var(--app-shell-header-height))]! p-8!  rounded-lg">
                    <div className="size-full rounded-lg  overflow-hidden">
                        <Editor
                            height="100%"
                            width="100%"
                            className="rounded-lg  overflow-hidden"
                            defaultLanguage="yaml"
                            defaultValue={scene.configuration}
                            onMount={(editor) => {
                                editor.updateOptions({
                                    fontSize: window.innerWidth < 768 ? 14 : 16,
                                    minimap: { enabled: false },
                                })
                            }}
                        />
                    </div>
                </BackgroundBeamsWithCollision>
            </AppShell.Main>
            <AppShell.Aside>xxx</AppShell.Aside>
        </AppShell>
    )
}
