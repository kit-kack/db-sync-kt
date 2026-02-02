import { sceneApis } from '@/api/scene'
import { $bannerUi } from '@/store/ui'
import {
    AppShell,
    Button,
    Center,
    Divider,
    Group,
    Loader,
    SegmentedControl,
    Text,
    ThemeIcon,
} from '@mantine/core'
import {
    RiArrowGoBackLine,
    RiArrowRightDoubleLine,
    RiCodeAiLine,
    RiEye2Line,
    RiPlayFill,
    RiRestartLine,
    RiSave2Line,
    RiStopFill,
} from '@remixicon/react'
import { useMount, useRequest, useTitle } from 'ahooks'
import { useAtomValue, useSetAtom } from 'jotai'
import { type LoaderFunctionArgs } from 'react-router'
import { DatabaseCard } from './database'
import { BackgroundBeamsWithCollision } from '@/components/ui/background-beams-with-collision'
import { store } from '@/store'
import {
    $configurationChanged,
    $initScene,
    $nowConfiguration,
    $nowScene,
    resetConfiguration,
    saveConfiguration,
    type SceneInstance,
} from '@/store/scene'
import { parseConfiguration } from '@/utils/scene/runtime-configuration'
import { SceneConfigurationEditor } from './SceneConfigurationEditor'
import { fileApis } from '@/api/file'
import { FileList } from './file'
import { DbSyncStatus, useDbSync } from './hooks/useDbSync'

export async function sceneClientLoader(loader: LoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    const scene = await sceneApis.details(sceneId)
    const newScene: SceneInstance = {
        ...scene,
        conf: parseConfiguration(scene.configuration) || {},
    }
    store.set($initScene, structuredClone(newScene))
    store.set($nowScene, newScene)
    store.set($nowConfiguration, newScene.configuration)
    return { scene: newScene }
}

export function ScenePage() {
    const scene = useAtomValue($nowScene)
    const setBannerUi = useSetAtom($bannerUi)
    const configurationChanged = useAtomValue($configurationChanged)

    const {
        data: fileList,
        loading: fileListLoading,
        refresh: refreshFileList,
    } = useRequest(async () => fileApis.listFiles(scene.id), {
        refreshDeps: [scene.id], // 当 scene.id 变化时自动刷新
    })
    const { status, startSync, stopSync } = useDbSync({ refreshFileList })

    useTitle(`[${scene.name}]数据库同步工具`)

    useMount(() => {
        // setBannerUi(() => <div>Scene Page {scene.id}</div>)
        return () => setBannerUi(null)
    })

    return (
        <AppShell
            header={{ height: 60 }}
            aside={{ width: 340, breakpoint: 'md', collapsed: { desktop: false, mobile: true } }}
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

                    <Group className="absolute! right-4">
                        {configurationChanged && (
                            <>
                                <Button
                                    variant="transparent"
                                    size="xs"
                                    leftSection={<RiArrowGoBackLine size={16} />}
                                    onClick={() => resetConfiguration()}
                                >
                                    还原
                                </Button>
                                <Button
                                    size="xs"
                                    variant="light"
                                    leftSection={<RiSave2Line size={16} />}
                                    onClick={() => saveConfiguration()}
                                >
                                    保存
                                </Button>

                                <Divider orientation="vertical" />
                            </>
                        )}
                        {/* <RiPlayFill size={16} color="green" /> */}
                        {status === DbSyncStatus.RUNNING && (
                            <Button
                                size="xs"
                                leftSection={<Loader color="blue" size={16} />}
                                rightSection={<RiStopFill size={16} color="red" />}
                                onClick={stopSync}
                            >
                                运行中
                            </Button>
                        )}
                        {status !== DbSyncStatus.RUNNING && status !== null && (
                            <Button
                                size="xs"
                                leftSection={
                                    <ThemeIcon color="green" variant="transparent">
                                        <RiRestartLine size={16} color="var(--ti-color)" />
                                    </ThemeIcon>
                                }
                                onClick={startSync}
                            >
                                重启
                            </Button>
                        )}
                        {status === null && (
                            <Button
                                size="xs"
                                leftSection={
                                    <ThemeIcon color="green" variant="transparent">
                                        <RiPlayFill size={16} color="var(--ti-color)" />
                                    </ThemeIcon>
                                }
                                onClick={startSync}
                            >
                                启动
                            </Button>
                        )}
                    </Group>
                </Center>
            </AppShell.Header>
            <AppShell.Main className="p-0! px-0! py-0! min-h-[unset]! relative">
                <SegmentedControl
                    size="xs"
                    radius={0}
                    className="absolute! top-0 right-0 rounded-0!"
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
                <BackgroundBeamsWithCollision className="h-[calc(100vh-var(--app-shell-header-height))]! p-8!  rounded-lg">
                    <div className="size-full rounded-lg  overflow-hidden">
                        <SceneConfigurationEditor key={scene.id} />
                    </div>
                </BackgroundBeamsWithCollision>
            </AppShell.Main>
            <AppShell.Aside className="p-0!">
                <FileList
                    files={fileList}
                    loading={fileListLoading}
                    onRefresh={refreshFileList}
                    sceneId={scene.id}
                    key={`file-list-${scene.id}`} // 更明确的 key 命名
                />
            </AppShell.Aside>
        </AppShell>
    )
}
