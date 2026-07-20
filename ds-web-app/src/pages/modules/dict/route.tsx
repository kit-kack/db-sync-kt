import {readSceneInClientLoader} from '@/utils/scene/scene-operate'
import {useAtomValue} from 'jotai'
import type {LoaderFunctionArgs} from 'react-router'
import {ALL_GROUPS} from '../all-groups'
import {ModuleCodeButton} from '../_base/ModuleCodeButton'
import {
    ActionIcon,
    AppShell,
    Autocomplete,
    type AutocompleteProps,
    Button,
    Center,
    Group,
    Loader,
    Mark,
    Menu,
    NumberInput,
    type OptionsFilter,
    TableTd,
    TextInput,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import {
    RiAddLine,
    RiArrowDownSLine,
    RiDeleteBin6Line,
    RiDownloadCloudLine,
    RiDraggable,
    RiFileWord2Line,
    RiMessageAi3Line,
    RiPlayFill,
    RiQuestionnaireLine,
    RiQuillPenAiLine,
    RiResetLeftLine,
    RiSortNumberAsc,
} from '@remixicon/react'
import ExtensionIcon from '@assets/better-window-ai-extension.svg?react'
import {useGetDictData} from './hooks/useGetDictData'
import {formatTime} from '@/utils/misc'
import {AiConfigButton} from '@/components/ai/AiConfigButton'
import {useAiAction} from '@/components/ai/hooks/useAiAction'
import {useMemo, useState} from 'react'
import {DataTable, DataTableDraggableRow} from 'mantine-datatable'
import {useEnhancedDictList} from './hooks/useEnhancedDictList'
import {CacheableIco} from '@/components/CacheableIco'
import {$ai} from '@/store/ai'
import {notifications} from '@mantine/notifications'
import {DragDropContext, Draggable, Droppable, type DropResult} from '@hello-pangea/dnd'
import {showConfirmModal} from '@/utils/showModal'
import type {ResolvedDictResult} from './components/ResolveCopyDictContentModal'
import ResolveCopyDictContentModal from './components/ResolveCopyDictContentModal'
import {useGenSql} from './hooks/useGenSql'
import {useEventListener} from 'ahooks'
import type {ChatCompletionMessageFunctionToolCall} from 'openai/resources/index.mjs'
import {TextAnimate} from '@/components/ui/text-animate'
import {isEmpty} from 'lodash-es'
import type {AiAction} from '@/components/ai/type'
import {dictGenPrompt} from './prompt'
import {$isAdminMode} from '@/store/user'
import {showSortStepModal} from './components/SortStepModal'

export async function dictGenClientLoader(loader: LoaderFunctionArgs) {
    const result = await readSceneInClientLoader(loader)
    const isValid = result.scene?.moduleList?.some(
        (module) => module.domain === ALL_GROUPS.DICT_GEN.group,
    )
    if (!isValid) {
        throw new Error('not support')
    }

    return result
}

function AiAutocompleteTips({ value }: { value: string }) {
    return (
        <TextAnimate animation="blurIn" as="span">
            {value}
        </TextAnimate>
    )
}

export function DictGenPage() {
    const { dataLoading, refreshDictData, localDictCacheTime, localDictCacheData } =
        useGetDictData()

    const isAdminMode = useAtomValue($isAdminMode)

    const ai = useAtomValue($ai)
    const {
        nowDictGroup,
        enhancedDictList,
        switchDictGroupData,
        modifyRowValue,
        deleteRow,
        resetAll,
        addNewRow,
        addNewRowList,
        genSortAsc,
        genNumCodeAsc,
        setNowDictGroup,
        handleTableDataDragSwap,
    } = useEnhancedDictList()

    const [localDictCacheGroupOptionList, localGroupRenderMap] = useMemo(() => {
        const list = []
        const map: Record<string, string> = {}
        for (const group of Object.values(localDictCacheData)) {
            list.push({
                value: group.code,
                innerLabel: group.code + ' - ' + group.name,
            })
            map[group.code] = group.code + ' - ' + group.name
        }
        // 需要按字母排序
        list.sort((a, b) => (a.value && b.value ? a.value.localeCompare(b.value) : 0))

        return [list, map]
    }, [localDictCacheData])

    const [aiAutocompleteDictCodeMap, setAiAutocompleteDictCodeMap] = useState<
        Record<string, string>
    >({})

    const [dictSearch, setDictSearch] = useState('')

    const filteredDictOptions = useMemo(() => {
        if (!dictSearch) return localDictCacheGroupOptionList
        const query = dictSearch.toLowerCase()
        return localDictCacheGroupOptionList.filter(
            (opt) =>
                opt.value.toLowerCase().includes(query) ||
                opt.innerLabel.toLowerCase().includes(query),
        )
    }, [localDictCacheGroupOptionList, dictSearch])

    const dictFilter: OptionsFilter = ({ options }) => options

    function highlightMatch(text: string, query: string) {
        if (!query) return <span>{text}</span>
        const idx = text.toLowerCase().indexOf(query.toLowerCase())
        if (idx === -1) return <span>{text}</span>
        return (
            <span>
                {text.slice(0, idx)}
                <Mark>{text.slice(idx, idx + query.length)}</Mark>
                {text.slice(idx + query.length)}
            </span>
        )
    }

    function onSelectGroupCode(gcode: string) {
        const groupData = localDictCacheData[gcode]!
        switchDictGroupData(groupData)
    }

    const renderAutocompleteOption: AutocompleteProps['renderOption'] = ({ option }) => {
        const label = localGroupRenderMap[option.value] || option.value
        const dashIdx = label.indexOf(' - ')
        const code = dashIdx !== -1 ? label.slice(0, dashIdx) : label
        const name = dashIdx !== -1 ? label.slice(dashIdx + 3) : ''
        return (
            <span>
                {highlightMatch(code, dictSearch)}
                {name && (
                    <>
                        {' - '}
                        {highlightMatch(name, dictSearch)}
                    </>
                )}
            </span>
        )
    }

    const aiAction: AiAction = {
        feature: '生成码值',
        prompt: dictGenPrompt,
        produce(promptTemplate, type) {
            if (type !== 'normal') {
                const dictList = enhancedDictList
                    .filter((item) => isEmpty(item.code) && !isEmpty(item.text))
                    .map((item) => item.text)
                if (
                    dictList.length === 0 ||
                    dictList.every((item) => !isEmpty(aiAutocompleteDictCodeMap[item]))
                ) {
                    return false
                }
                return promptTemplate.replace('{{DICT_LIST}}', JSON.stringify(dictList))
            }

            // 获取所有的中文字典项列表
            const dictList = enhancedDictList.map((item) => item.text)
            return promptTemplate.replace('{{DICT_LIST}}', JSON.stringify(dictList))
        },
        processWhenNoExtension(result) {
            // 解析结果
            try {
                const dictObj = JSON.parse(result)
                setNowDictGroup((draft) => {
                    for (const item of draft.children) {
                        if (dictObj[item.text]) {
                            item.code = dictObj[item.text]
                        }
                    }
                })
            } catch (e) {
                console.error(e)
                notifications.show({
                    title: '解析结果失败',
                    message: String(e),
                    color: 'red',
                })
            }
        },
        processWhenHasExtension(result) {
            const funcCall = result.choices[0]?.message
                ?.tool_calls?.[0] as ChatCompletionMessageFunctionToolCall
            if (funcCall) {
                const args = JSON.parse(funcCall.function.arguments)
                setAiAutocompleteDictCodeMap(args.result)
            }
        },
    }

    const {
        openAiWindow,
        openResolveAiResultModal,
        isAiTriggered,
        isWindowAiAvailable,
        triggerAiAction,
    } = useAiAction(aiAction)

    useEventListener('keydown', (e) => {
        if (e.key === 'Tab') {
            if (Object.keys(aiAutocompleteDictCodeMap).length > 0) {
                e.preventDefault()
                for (const [text, code] of Object.entries(aiAutocompleteDictCodeMap)) {
                    // 替换选中的文本
                    setNowDictGroup((draft) => {
                        for (const item of draft.children) {
                            if (item.text === text) {
                                item.code = code
                            }
                        }
                    })
                }
                setAiAutocompleteDictCodeMap({})
            }
        }
    })

    const handleDragEnd = (result: DropResult) => {
        if (!result.destination) return
        handleTableDataDragSwap(result.source.index, result.destination.index)
    }

    // --------------------- 解析WORD复制内容 ---------------------
    function showResolveCopyDictContentDialog() {
        showConfirmModal<ResolvedDictResult>((options) => {
            return {
                size: '30vw',
                title: '解析WORD复制内容',
                children: (
                    <ResolveCopyDictContentModal
                        {...options}
                        localDictCacheData={localDictCacheData}
                    />
                ),
            }
        }).then((result) => {
            // 没有匹配的字典组时直接添加
            if (result.group === null) {
                addNewRowList(result.dictList)
                return
            }
            // 先切换到匹配的字典组
            onSelectGroupCode(result.group)
            addNewRowList(result.dictList)
        })
    }

    // --------------------- 生成SQL ---------------------
    const { generateSql, generateLoading } = useGenSql()

    return (
        <AppShell header={{ height: 60 }}>
            <AppShell.Header>
                <Center className="w-full! relative" h={60}>
                    <Group className="absolute! left-8">
                        <Tooltip label="刷新本地字典缓存">
                            <Button
                                variant="subtle"
                                size="xs"
                                loading={dataLoading}
                                onClick={refreshDictData}
                                leftSection={
                                    <RiDownloadCloudLine size="16" color="var(--button-color)" />
                                }
                            >
                                {formatTime(localDictCacheTime)}
                            </Button>
                        </Tooltip>
                    </Group>
                    <Group className="absolute! right-8" gap="lg">
                        {isAiTriggered && (
                            <Button
                                variant="transparent"
                                size="xs"
                                leftSection={<Loader size={12} type="bars" />}
                            >
                                AI触发中
                            </Button>
                        )}
                        <Tooltip label="解析WORD复制内容">
                            <ActionIcon
                                variant="subtle"
                                color="blue"
                                size="xs"
                                aria-label="解析WORD复制内容"
                                onClick={showResolveCopyDictContentDialog}
                            >
                                <RiFileWord2Line size="16" color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                        <Tooltip label="重置">
                            <ActionIcon
                                variant="subtle"
                                color="red"
                                size="xs"
                                aria-label="重置"
                                onClick={resetAll}
                            >
                                <RiResetLeftLine size="16" color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                        <Button
                            size="xs"
                            leftSection={
                                generateLoading ? (
                                    <Loader color="blue" size={16} />
                                ) : (
                                    <RiPlayFill size={16} color="var(--mantine-color-green-6)" />
                                )
                            }
                            disabled={generateLoading}
                            onClick={() => generateSql(nowDictGroup)}
                        >
                            生成
                        </Button>
                    </Group>
                </Center>
            </AppShell.Header>
            <AppShell.Main className="p-0! px-0! py-0! min-h-[unset]! relative">
                <Group className="absolute! bottom-2 right-2 z-20">
                    {isAdminMode && (
                        <Tooltip label="帮助">
                            <ActionIcon
                                size="xs"
                                radius="xl"
                                variant="transparent"
                                onClick={() =>
                                    window.open('/docs/code/dict/fetch-data.html', '_blank')
                                }
                            >
                                <RiQuestionnaireLine color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                    )}

                    <ModuleCodeButton group={ALL_GROUPS.DICT_GEN} />
                    <AiConfigButton {...aiAction} />
                </Group>
                <div className="h-[calc(100vh-var(--app-shell-header-height))]! p-8!  ">
                    <div className="size-full rounded-lg  overflow-hidden">
                        <form>
                            <Group grow className="mb-4">
                                <Autocomplete
                                    label="字典编码"
                                    data={filteredDictOptions}
                                    filter={dictFilter}
                                    renderOption={renderAutocompleteOption}
                                    onOptionSubmit={onSelectGroupCode}
                                    value={nowDictGroup.code}
                                    onChange={(val) => {
                                        setDictSearch(val)
                                        setNowDictGroup((draft) => {
                                            draft.code = val
                                        })
                                    }}
                                />
                                <TextInput
                                    label="字典名称"
                                    value={nowDictGroup.name}
                                    onChange={(e) =>
                                        setNowDictGroup((draft) => {
                                            draft.name = e.target.value
                                        })
                                    }
                                />
                            </Group>

                            <DragDropContext onDragEnd={handleDragEnd}>
                                <DataTable
                                    withTableBorder
                                    borderRadius="sm"
                                    withColumnBorders
                                    striped
                                    highlightOnHover
                                    height="max(60vh,400px)"
                                    tableWrapper={({ children }) => (
                                        <Droppable droppableId="datatable">
                                            {(provided) => (
                                                <div
                                                    {...provided.droppableProps}
                                                    ref={provided.innerRef}
                                                >
                                                    {children}
                                                    {provided.placeholder}
                                                </div>
                                            )}
                                        </Droppable>
                                    )}
                                    emptyState={
                                        <Button
                                            style={{ pointerEvents: 'all' }}
                                            onClick={() => addNewRow(null, 0)}
                                        >
                                            新增一行数据
                                        </Button>
                                    }
                                    // provide data
                                    records={enhancedDictList}
                                    styles={{ table: { tableLayout: 'fixed' } }}
                                    // define columns
                                    rowFactory={({ record, index, rowProps, children }) => (
                                        <Draggable
                                            key={record.id}
                                            draggableId={record.id}
                                            index={index}
                                        >
                                            {(provided, snapshot) => (
                                                <DataTableDraggableRow
                                                    isDragging={snapshot.isDragging}
                                                    {...rowProps}
                                                    // 👇 custom class name for styling
                                                    // className={clsx(
                                                    //     rowProps.className,
                                                    //     classes.draggableRow,
                                                    // )}
                                                    {...provided.draggableProps}
                                                >
                                                    <TableTd>
                                                        {/** 👇 custom drag handle */}
                                                        <Center
                                                            {...provided.dragHandleProps}
                                                            ref={provided.innerRef}
                                                        >
                                                            <ThemeIcon
                                                                size="16"
                                                                variant="transparent"
                                                            >
                                                                <RiDraggable
                                                                    size="24"
                                                                    color="var(--ti-color)"
                                                                />
                                                            </ThemeIcon>
                                                        </Center>
                                                    </TableTd>
                                                    {children}
                                                </DataTableDraggableRow>
                                            )}
                                        </Draggable>
                                    )}
                                    columns={[
                                        { accessor: '', hiddenContent: true, width: 30 },
                                        {
                                            accessor: 'sort',
                                            // this column has a custom title
                                            title: (
                                                <Group gap="xs">
                                                    <span>排序</span>
                                                    <ActionIcon
                                                        size="xs"
                                                        variant="transparent"
                                                        radius="xs"
                                                        onClick={() =>
                                                            showSortStepModal(genSortAsc)
                                                        }
                                                    >
                                                        <RiSortNumberAsc color="var(--ai-color)" />
                                                    </ActionIcon>
                                                </Group>
                                            ),
                                            width: 150,
                                            render(record, index) {
                                                return (
                                                    <NumberInput
                                                        defaultValue={record.sort}
                                                        hideControls
                                                        classNames={{
                                                            input: 'border-none! bg-transparent!',
                                                        }}
                                                        onBlurCapture={(event) =>
                                                            modifyRowValue(
                                                                index,
                                                                'sort',
                                                                Number(event.target.value),
                                                            )
                                                        }
                                                    />
                                                )
                                            },
                                        },
                                        {
                                            accessor: 'code',
                                            cellsClassName: 'w-full h-full relative',
                                            title: (
                                                <Group gap="xs" align="center">
                                                    <span>码值</span>
                                                    <Button.Group>
                                                        {isWindowAiAvailable &&
                                                        ai.pluginEnabled !== false ? (
                                                            <Button
                                                                variant="light"
                                                                size="xs"
                                                                leftSection={
                                                                    <ExtensionIcon
                                                                        width="16"
                                                                        height="16"
                                                                    />
                                                                }
                                                                onClick={() => triggerAiAction()}
                                                            >
                                                                AI{aiAction.feature}
                                                            </Button>
                                                        ) : (
                                                            <Button
                                                                variant="light"
                                                                size="xs"
                                                                leftSection={
                                                                    <CacheableIco
                                                                        url={ai.url}
                                                                        size="16"
                                                                    >
                                                                        <RiMessageAi3Line
                                                                            size="16"
                                                                            color="var(--button-color)"
                                                                        />
                                                                    </CacheableIco>
                                                                }
                                                                onClick={openAiWindow}
                                                            >
                                                                AI{aiAction.feature}
                                                            </Button>
                                                        )}
                                                        <Menu>
                                                            <Menu.Target>
                                                                <Button
                                                                    variant="light"
                                                                    size="xs"
                                                                    px="xs"
                                                                >
                                                                    <RiArrowDownSLine
                                                                        size="16"
                                                                        color="var(--button-color)"
                                                                    />
                                                                </Button>
                                                            </Menu.Target>
                                                            <Menu.Dropdown>
                                                                <Menu.Item
                                                                    leftSection={
                                                                        <RiSortNumberAsc
                                                                            size="16"
                                                                            color="var(--mantine-color-text)"
                                                                        />
                                                                    }
                                                                    onClick={genNumCodeAsc}
                                                                >
                                                                    数字递增
                                                                </Menu.Item>
                                                                {isWindowAiAvailable &&
                                                                    ai.pluginEnabled && (
                                                                        <Menu.Item
                                                                            leftSection={
                                                                                <CacheableIco
                                                                                    url={ai.url}
                                                                                    size="16"
                                                                                >
                                                                                    <RiMessageAi3Line
                                                                                        size="16"
                                                                                        color="var(--mantine-color-text)"
                                                                                    />
                                                                                </CacheableIco>
                                                                            }
                                                                            onClick={openAiWindow}
                                                                        >
                                                                            跳转AI平台
                                                                        </Menu.Item>
                                                                    )}
                                                                <Menu.Item
                                                                    leftSection={
                                                                        <RiQuillPenAiLine
                                                                            size="16"
                                                                            color="var(--mantine-color-text)"
                                                                        />
                                                                    }
                                                                    onClick={
                                                                        openResolveAiResultModal
                                                                    }
                                                                >
                                                                    解析AI结果
                                                                </Menu.Item>
                                                            </Menu.Dropdown>
                                                        </Menu>
                                                    </Button.Group>
                                                </Group>
                                            ),
                                            render(record, index) {
                                                const aiAutocomplete = record.code
                                                    ? undefined
                                                    : aiAutocompleteDictCodeMap[record.text]
                                                return (
                                                    <>
                                                        <TextInput
                                                            defaultValue={record.code}
                                                            classNames={{
                                                                input: 'border-none! bg-transparent!',
                                                            }}
                                                            onBlurCapture={(e) => {
                                                                modifyRowValue(
                                                                    index,
                                                                    'code',
                                                                    e.target.value,
                                                                )
                                                            }}
                                                            rightSection={
                                                                isWindowAiAvailable &&
                                                                ai.pluginEnabled !== false &&
                                                                aiAutocomplete && (
                                                                    <AiAutocompleteTips
                                                                        value={aiAutocomplete}
                                                                    />
                                                                )
                                                            }
                                                        />
                                                    </>
                                                )
                                            },
                                        },
                                        {
                                            accessor: 'text',
                                            title: '文本',
                                            render(record, index) {
                                                return (
                                                    <TextInput
                                                        defaultValue={record.text}
                                                        classNames={{
                                                            input: 'border-none! bg-transparent!',
                                                        }}
                                                        onBlurCapture={(e) => {
                                                            modifyRowValue(
                                                                index,
                                                                'text',
                                                                e.target.value,
                                                            )
                                                        }}
                                                    />
                                                )
                                            },
                                        },
                                        {
                                            accessor: 'action',
                                            title: '操作',
                                            width: 150,
                                            render(record, index) {
                                                return (
                                                    <Group>
                                                        <ActionIcon
                                                            variant="subtle"
                                                            onClick={() =>
                                                                addNewRow(null, index + 1)
                                                            }
                                                        >
                                                            <RiAddLine
                                                                size="16"
                                                                color="var(--ai-color)"
                                                            />
                                                        </ActionIcon>
                                                        <ActionIcon
                                                            variant="subtle"
                                                            onClick={() => deleteRow(index)}
                                                        >
                                                            <RiDeleteBin6Line
                                                                size="16"
                                                                color="var(--ai-color)"
                                                            />
                                                        </ActionIcon>
                                                    </Group>
                                                )
                                            },
                                        },
                                    ]}
                                />
                            </DragDropContext>
                        </form>
                    </div>
                </div>
            </AppShell.Main>
        </AppShell>
    )
}
