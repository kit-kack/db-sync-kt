import { sceneApis } from '@/api/scene'
import { $bannerUi } from '@/store/ui'
import { AppShell, Center, Group } from '@mantine/core'
import { RiArrowRightDoubleLine } from '@remixicon/react'
import { useMount } from 'ahooks'
import { useSetAtom } from 'jotai'
import { type ClientLoaderFunctionArgs, useLoaderData } from 'react-router'
import { DatabaseCard } from './database'

export async function sceneClientLoader(loader: ClientLoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    const scene = await sceneApis.details(sceneId)
    return { scene }
}

export function ScenePage() {
    const { scene } = useLoaderData<GetLoaderData<typeof sceneClientLoader>>()
    const setBannerUi = useSetAtom($bannerUi)

    useMount(() => {
        setBannerUi(() => <div>Scene Page {scene.id}</div>)

        return () => setBannerUi(null)
    })

    return (
        <AppShell
            layout="alt"
            header={{ height: 60 }}
            aside={{ width: 300, breakpoint: 'md', collapsed: { desktop: false, mobile: true } }}
            padding="md"
        >
            <AppShell.Header>
                <Center className="h-full">
                    <Group>
                        <DatabaseCard host="localhost" type="mysql" schema="test" />
                        <RiArrowRightDoubleLine />
                        <DatabaseCard host="localhost" type="mysql" schema="test" />
                    </Group>
                </Center>
            </AppShell.Header>
            <AppShell.Main>
                <DatabaseCard host="localhost" type="mysql" schema="test" />
            </AppShell.Main>
            <AppShell.Aside>xxx</AppShell.Aside>
        </AppShell>
    )
}