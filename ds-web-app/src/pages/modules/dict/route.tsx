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
    RiResetLeftLine,
    RiSortNumberAsc,
} from '@remixicon/react'
import {useGetDictData} from './hooks/useGetDictData'
import {formatTime} from '@/utils/misc'
import {useMemo, useState} from 'react'
import {DataTable, DataTableDraggableRow} from 'mantine-datatable'
import {useEnhancedDictList} from './hooks/useEnhancedDictList'
import {notifications} from '@mantine/notifications'
import {DragDropContext, Draggable, Droppable, type DropResult} from '@hello-pangea/dnd'
import {showConfirmModal} from '@/utils/showModal'
import type {ResolvedDictResult} from './components/ResolveCopyDictContentModal'
import ResolveCopyDictContentModal from './components/ResolveCopyDictContentModal'
import {useGenSql} from './hooks/useGenSql'
import {aiApis} from '@/api/ai'
import {isEmpty} from 'lodash-es'
import {$sceneId} from '@/store/scene'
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

export function DictGenPage() {
    const { dataLoading, refreshDictData, localDictCacheTime, localDictCacheData } =
        useGetDictData()

    const isAdminMode = useAtomValue($isAdminMode)
    const sceneId = useAtomValue($sceneId)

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

    const [aiGenerating, setAiGenerating] = useState(false)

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

    async function generateCodesByAi() {
        const texts = Array.from(
            new Set(
                enhancedDictList
                    .map((item) => item.text.trim())
                    .filter((text) => !isEmpty(text)),
            ),
        )
        if (texts.length === 0) {
            notifications.show({
                message: '请先填写字典文本',
                color: 'yellow',
            })
            return
        }
        setAiGenerating(true)
        try {
            const { codes } = await aiApis.generateDictCodes(sceneId, texts)
            const matchedCount = enhancedDictList.filter(
                (item) => codes[item.text] !== undefined,
            ).length
            if (matchedCount === 0) {
                notifications.show({
                    title: 'AI生成码值',
                    message: 'AI未返回匹配的码值，请检查AI配置后重试',
                    color: 'yellow',
                })
                return
            }
            setNowDictGroup((draft) => {
                for (const item of draft.children) {
                    const code = codes[item.text]
                    if (code !== undefined) {
                        item.code = code
                    }
                }
            })
            notifications.show({
                title: 'AI生成码值',
                message: `已为 ${matchedCount} 条字典项生成码值`,
                color: 'green',
            })
        } catch (e) {
            console.error(e)
        } finally {
            setAiGenerating(false)
        }
    }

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
                                                        <Button
                                                            variant="light"
                                                            size="xs"
                                                            loading={aiGenerating}
                                                            leftSection={
                                                                <RiMessageAi3Line
                                                                    size="16"
                                                                    color="var(--button-color)"
                                                                />
                                                            }
                                                            onClick={generateCodesByAi}
                                                        >
                                                            AI生成码值
                                                        </Button>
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
                                                            </Menu.Dropdown>
                                                        </Menu>
                                                    </Button.Group>
                                                </Group>
                                            ),
                                            render(record, index) {
                                                return (
                                                    <TextInput
                                                        value={record.code}
                                                        classNames={{
                                                            input: 'border-none! bg-transparent!',
                                                        }}
                                                        onChange={(e) =>
                                                            modifyRowValue(
                                                                index,
                                                                'code',
                                                                e.target.value,
                                                            )
                                                        }
                                                    />
                                                )
                                            },
                                        },
                                        {
                                            accessor: 'text',
                                            title: '文本',
                                            render(record, index) {
                                                return (
                                                    <TextInput
                                                        value={record.text}
                                                        classNames={{
                                                            input: 'border-none! bg-transparent!',
                                                        }}
                                                        onChange={(e) => {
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
