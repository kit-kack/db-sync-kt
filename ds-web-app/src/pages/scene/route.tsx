import type {FileListRef} from "@components/file";
import {FileList} from "@components/file";
import type {LoaderFunctionArgs} from "react-router";
import type {VisualEditorRef} from "./tabs/VisualEditor";
import {VisualEditor} from "./tabs/VisualEditor";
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
} from "@mantine/core";
import {useMediaQuery} from "@mantine/hooks";
import {
    RiArrowGoBackLine,
    RiArrowRightDoubleLine,
    RiCodeLine,
    RiListView,
    RiPlayFill,
    RiQuestionnaireLine,
    RiRefreshLine,
    RiRestartLine,
    RiSave2Line,
    RiStopFill,
} from "@remixicon/react";
import {useMount, useTitle} from "ahooks";
import {useAtomValue, useSetAtom} from "jotai";
import {useRef, useState} from "react";
import {$canEditScene, $configurationChanged, $nowScene, SceneMode} from "@/store/scene";
import {$statisticsUi} from "@/store/ui";
import {readSceneInClientLoader, resetRuntimeConf, saveRuntimeConf} from "@/utils/scene/scene-operate";
import {ModuleCodeButton} from "../modules/_base/ModuleCodeButton";
import {ALL_GROUPS} from "../modules/all-groups";
import {DatabaseCard} from "./database";
import {DbSyncStatus, useDbSync} from "./hooks/useDbSync";
import {useSwitchMode} from "./hooks/useSwitchMode";
import {SceneConfigurationEditor} from "./tabs/SceneConfiguration";

export async function sceneClientLoader(loader: LoaderFunctionArgs) {
    return await readSceneInClientLoader(loader);
}

function StatisticsBlock() {
    const statisticsUiFunc = useAtomValue($statisticsUi);
    if (statisticsUiFunc) {
        return statisticsUiFunc;
    }
    return null;
}

export function ScenePage() {
    const scene = useAtomValue($nowScene);
    const canEdit = useAtomValue($canEditScene);
    const setStatisticsUi = useSetAtom($statisticsUi);
    const configurationChanged = useAtomValue($configurationChanged);
    const isLargeScreen = useMediaQuery(`(width >= 1600px)`);
    const fileListRef = useRef<FileListRef>(null);
    const refreshFileList = () => fileListRef.current?.refresh();
    const { status, startSync, stopSync } = useDbSync({ refreshFileList });
    const { mode, loading, switchMode } = useSwitchMode();

    const visualEditorRef = useRef<VisualEditorRef>(null);
    const [tableListLoading, setTableListLoading] = useState(false);

    useTitle(`[${scene.name}]数据库同步工具`);

    useMount(() => {
        // setStatisticsUi(() => <div>Scene Page {scene.id}</div>)
        return () => setStatisticsUi(null);
    });

    return (
        <AppShell
            header={{ height: 60 }}
            aside={{ width: 330, breakpoint: "md", collapsed: { desktop: false, mobile: true } }}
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
                                            leftSection={(
                                                <RiArrowGoBackLine
                                                    size={16}
                                                    className="md:max-lg:hidden"
                                                    color="var(--button-color)"
                                                />
                                            )}
                                            onClick={() => resetRuntimeConf()}
                                        >
                                            还原
                                        </Button>
                                        {canEdit && (
                                            <Button
                                                size="xs"
                                                variant="light"
                                                leftSection={(
                                                    <RiSave2Line
                                                        size={16}
                                                        color="var(--button-color)"
                                                    />
                                                )}
                                                onClick={() => saveRuntimeConf()}
                                            >
                                                保存
                                            </Button>
                                        )}
                                    </>
                                )}
                                {!isLargeScreen && (
                                    <>
                                        <Tooltip label="还原">
                                            <ActionIcon
                                                variant="transparent"
                                                size="xs"
                                                onClick={() => resetRuntimeConf()}
                                            >
                                                <RiArrowGoBackLine
                                                    size={16}
                                                    className="md:max-lg:hidden"
                                                    color="var(--ai-color)"
                                                />
                                            </ActionIcon>
                                        </Tooltip>
                                        {canEdit && (
                                            <Tooltip label="保存">
                                                <ActionIcon
                                                    size="xs"
                                                    variant="transparent"
                                                    onClick={() => saveRuntimeConf()}
                                                >
                                                    <RiSave2Line
                                                        size={16}
                                                        color="var(--ai-color)"
                                                    />
                                                </ActionIcon>
                                            </Tooltip>
                                        )}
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
                <Group className="absolute! bottom-2 right-2 z-20">
                    {mode === SceneMode.VISUAL && (
                        <Tooltip label="刷新">
                            <ActionIcon
                                size="xs"
                                variant="transparent"
                                loading={tableListLoading}
                                onClick={() => visualEditorRef.current?.refreshTableList()}
                            >
                                <RiRefreshLine color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                    )}

                    <Tooltip label="切换模式">
                        <ActionIcon
                            size="xs"
                            variant="transparent"
                            loading={loading}
                            onClick={switchMode}
                        >
                            {mode === SceneMode.CODE
                                ? (
                                        <RiListView color="var(--ai-color)" />
                                    )
                                : (
                                        <RiCodeLine color="var(--ai-color)" />
                                    )}
                        </ActionIcon>
                    </Tooltip>
                    <Tooltip label="帮助">
                        <ActionIcon
                            size="xs"
                            variant="transparent"
                            onClick={() => window.open("/docs/guide/getting-started.html", "_blank")}
                        >
                            <RiQuestionnaireLine color="var(--ai-color)" />
                        </ActionIcon>
                    </Tooltip>
                    <ModuleCodeButton group={ALL_GROUPS.GENERAL_SYNC} />
                </Group>
                {/* <LightRays /> */}

                <div className="h-[calc(100vh-var(--app-shell-header-height))]! p-8! backdrop-blur-xs backdrop-brightness-95 dark:backdrop-brightness-180">
                    <div className="size-full rounded-lg">
                        {mode === SceneMode.VISUAL
                            ? (
                                    <VisualEditor
                                        key={`${scene.id}:${mode}`}
                                        ref={visualEditorRef}
                                        onLoadingChange={setTableListLoading}
                                    />
                                )
                            : (
                                    <SceneConfigurationEditor key={`${scene.id}:${mode}`} />
                                )}
                    </div>
                </div>
            </AppShell.Main>
            <AppShell.Aside>
                <AppShell.Section>
                    <Group justify="space-between" px="md" align="center" h={60} className="h-full">
                        <Text size="sm" fw={500}>
                            文件列表
                        </Text>
                        <Tooltip label="刷新">
                            <ActionIcon size="sm" variant="subtle" onClick={refreshFileList}>
                                <RiRefreshLine size={14} color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                    </Group>
                </AppShell.Section>
                <AppShell.Section grow my="xs" component={ScrollArea} px={2} scrollbars="y">
                    <FileList
                        ref={fileListRef}
                        sceneId={scene.id}
                        domain={ALL_GROUPS.GENERAL_SYNC.group}
                    />
                </AppShell.Section>

                <AppShell.Section p="md">
                    <StatisticsBlock />
                </AppShell.Section>
            </AppShell.Aside>
        </AppShell>
    );
}
