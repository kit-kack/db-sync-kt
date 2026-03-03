import { $statisticsUi } from '@/store/ui'
import {
    ActionIcon,
    AppShell,
    Button,
    Center,
    Divider,
    Group,
    Loader,
    ScrollArea,
    Text,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import {
    RiArrowGoBackLine,
    RiArrowRightDoubleLine,
    RiPlayFill,
    RiQuestionnaireLine,
    RiRefreshLine,
    RiRestartLine,
    RiSave2Line,
    RiStopFill,
} from '@remixicon/react'
import { useMount, useRequest, useTitle } from 'ahooks'
import { useAtomValue, useSetAtom } from 'jotai'
import { type LoaderFunctionArgs } from 'react-router'
import { DatabaseCard } from './database'
import { BackgroundBeamsWithCollision } from '@/components/ui/background-beams-with-collision'
import { $configurationChanged, $nowScene } from '@/store/scene'
import { SceneConfigurationEditor } from './tabs/SceneConfigurationEditor'
import { fileApis } from '@/api/file'
import { FileList } from './file'
import { DbSyncStatus, useDbSync } from './hooks/useDbSync'
import { useMediaQuery } from '@mantine/hooks'
import { showModal } from '@/utils/showModal'
import { RuleGallery } from './rules/RuleGallery'
import {
    readSceneInClientLoader,
    resetConfiguration,
    saveConfiguration,
} from '@/utils/scene/scene-operate'
import { ModuleCodeButton } from '../modules/_base/ModuleCodeButton'
import { ALL_GROUPS } from '../modules/all-groups'

export async function sceneClientLoader(loader: LoaderFunctionArgs) {
    return await readSceneInClientLoader(loader)
}

function StatisticsBlock() {
    const statisticsUiFunc = useAtomValue($statisticsUi)
    if (statisticsUiFunc) {
        return statisticsUiFunc
    }
    return null
}

export function ScenePage() {
    const scene = useAtomValue($nowScene)
    const setStatisticsUi = useSetAtom($statisticsUi)
    const configurationChanged = useAtomValue($configurationChanged)
    const isLargeScreen = useMediaQuery(`(width >= 1600px)`)
    const {
        data: fileList,
        loading: fileListLoading,
        refresh: refreshFileList,
    } = useRequest(async () => fileApis.listFiles(scene.id), {
        refreshDeps: [scene.id], // 当 scene.id 变化时自动刷新
    })
    const { status, startSync, stopSync } = useDbSync({ refreshFileList })
    // const [tab, setTab] = useState<'preview' | 'code'>('preview')

    useTitle(`[${scene.name}]数据库同步工具`)

    useMount(() => {
        // setStatisticsUi(() => <div>Scene Page {scene.id}</div>)
        return () => setStatisticsUi(null)
    })

    return (
        <AppShell
            header={{ height: 60 }}
            aside={{ width: 330, breakpoint: 'md', collapsed: { desktop: false, mobile: true } }}
        >
            <AppShell.Header>
                <Center className="w-full! relative" h={60}>
                    <Group>
                        <DatabaseCard source="dev" />
                        <ThemeIcon variant="transparent" color="gray">
                            <RiArrowRightDoubleLine color="var(--ti-color)" />
                        </ThemeIcon>
                        <DatabaseCard source="test" />
                    </Group>

                    <Group className="absolute! right-4">
                        {configurationChanged && (
                            <>
                                {isLargeScreen && (
                                    <>
                                        <Button
                                            variant="transparent"
                                            size="xs"
                                            leftSection={
                                                <RiArrowGoBackLine
                                                    size={16}
                                                    className="md:max-lg:hidden"
                                                    color="var(--button-color)"
                                                />
                                            }
                                            onClick={() => resetConfiguration()}
                                        >
                                            还原
                                        </Button>
                                        <Button
                                            size="xs"
                                            variant="light"
                                            leftSection={
                                                <RiSave2Line
                                                    size={16}
                                                    color="var(--button-color)"
                                                />
                                            }
                                            onClick={() => saveConfiguration()}
                                        >
                                            保存
                                        </Button>
                                    </>
                                )}
                                {!isLargeScreen && (
                                    <>
                                        <Tooltip label="还原">
                                            <ActionIcon
                                                variant="transparent"
                                                size="xs"
                                                onClick={() => resetConfiguration()}
                                            >
                                                <RiArrowGoBackLine
                                                    size={16}
                                                    className="md:max-lg:hidden"
                                                    color="var(--ai-color)"
                                                />
                                            </ActionIcon>
                                        </Tooltip>
                                        <Tooltip label="保存">
                                            <ActionIcon
                                                size="xs"
                                                variant="transparent"
                                                onClick={() => saveConfiguration()}
                                            >
                                                <RiSave2Line size={16} color="var(--ai-color)" />
                                            </ActionIcon>
                                        </Tooltip>
                                    </>
                                )}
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
                                    <RiRestartLine size={16} color="var(--mantine-color-green-6)" />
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
                                    <RiPlayFill size={16} color="var(--mantine-color-green-6)" />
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
                {/* <SegmentedControl
                    size="xs"
                    radius="xl"
                    className="absolute! top-0 right-0 "
                    data={[
                        {
                            value: 'preview',
                            label: <RiEye2Line size={16} color="var(--mantine-color-text)" />,
                        },
                        {
                            value: 'code',
                            label: <RiCodeAiLine size={16} color="var(--mantine-color-text)" />,
                        },
                    ]}
                    onChange={(value) => setTab(value as 'preview' | 'code')}
                /> */}
                <Group className="absolute! bottom-2 right-2 z-20">
                    <ActionIcon
                        size="xs"
                        radius="xl"
                        variant="transparent"
                        onClick={() =>
                            showModal((options) => ({
                                title: '规则',
                                size: '60vw',
                                children: <RuleGallery />,
                            }))
                        }
                    >
                        <RiQuestionnaireLine color="var(--ai-color)" />
                    </ActionIcon>
                    <ModuleCodeButton group={ALL_GROUPS.GENERAL_SYNC} />
                </Group>

                <BackgroundBeamsWithCollision className="h-[calc(100vh-var(--app-shell-header-height))]! p-8!  ">
                    <div className="size-full rounded-lg  overflow-hidden">
                        {/* <Tabs value={tab} className="h-full">
                            <Tabs.Panel value="preview" pt="xs" className="h-full">
                                <VisualEditor key={scene.id} />
                            </Tabs.Panel>
                            <Tabs.Panel value="code" pt="xs" className="h-full">
                                <SceneConfigurationEditor key={scene.id} />
                            </Tabs.Panel>
                        </Tabs> */}
                        <SceneConfigurationEditor key={scene.id} />
                    </div>
                </BackgroundBeamsWithCollision>
            </AppShell.Main>
            <AppShell.Aside>
                <AppShell.Section>
                    <Group justify="space-between" px="md" align="center" h={60} className="h-full">
                        <Text size="sm" fw={500}>
                            文件列表 {fileList && `(${fileList.length})`}
                        </Text>
                        <Tooltip label="刷新">
                            <ActionIcon
                                size="sm"
                                variant="subtle"
                                loading={fileListLoading}
                                onClick={refreshFileList}
                            >
                                <RiRefreshLine size={14} color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                    </Group>
                </AppShell.Section>
                <AppShell.Section grow my="xs" component={ScrollArea} px={2} scrollbars="y">
                    <FileList
                        files={fileList}
                        loading={fileListLoading}
                        onRefresh={refreshFileList}
                        sceneId={scene.id}
                        key={`file-list-${scene.id}`}
                    />
                </AppShell.Section>

                <AppShell.Section p="md">
                    <StatisticsBlock />
                </AppShell.Section>
            </AppShell.Aside>
        </AppShell>
    )
}
