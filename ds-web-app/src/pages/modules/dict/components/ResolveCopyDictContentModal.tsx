import { type ModalConfirmOptionsOrProps, showConfirmModal } from '@/utils/showModal'
import type { LocalDictGroup, LocalDictItem } from '../hooks/useGetDictData'
import { useEffect, useMemo, useState } from 'react'
import {
    findSimilarGroupList,
    isSameDictItem,
    MatchMode,
    type SimilarGroup,
} from '../utils/findSimilarGroupList'
import { Badge, Button, Checkbox, Divider, Group, Radio, Textarea, TextInput } from '@mantine/core'
import { DataTable } from 'mantine-datatable'

export type ResolvedDictResult = {
    group: string | null
    dictList: Partial<LocalDictItem>[]
}
function DictMatchTableModal(
    props: ModalConfirmOptionsOrProps<ResolvedDictResult> & {
        localDictCacheData: Record<string, LocalDictGroup>
        toAddDictList: Partial<LocalDictItem>[]
    },
) {
    const [matchMode, setMatchMode] = useState<MatchMode>(MatchMode.NonLimit)

    const finalSimilarGroupList = useMemo(() => {
        return findSimilarGroupList(props.localDictCacheData, props.toAddDictList, matchMode)
    }, [props.localDictCacheData, props.toAddDictList, matchMode])

    function useSelectedDictGroup(row: SimilarGroup) {
        props.onConfirm(async () => {
            // 获取选中的字典组
            return {
                group: row.code,
                dictList: props.toAddDictList.filter(
                    (item) => !row.matched.some((matchedItem) => isSameDictItem(item, matchedItem)),
                ),
            }
        })
        props.doConfirm()
    }

    return (
        <div>
            <Radio.Group
                className="mb-4"
                value={matchMode}
                onChange={setMatchMode as (value: string) => void}
            >
                <Group mt="xs">
                    <Radio value={MatchMode.NonLimit} label="不限制" />
                    <Radio value={MatchMode.CurrentHasNewDict} label="当前字典项>=已有字典项" />
                    <Radio value={MatchMode.TargetHasUnlistDict} label="当前字典项<=已有字典项" />
                </Group>
            </Radio.Group>

            <DataTable
                withTableBorder
                borderRadius="sm"
                withColumnBorders
                striped
                highlightOnHover
                height="50vh"
                // provide data
                records={finalSimilarGroupList}
                idAccessor="code"
                styles={{ table: { tableLayout: 'fixed' } }}
                // define columns

                columns={[
                    { accessor: 'code', title: '字典组' },
                    { accessor: 'name', title: '字典组名称' },
                    {
                        accessor: 'matched',
                        title: '匹配率',
                        render: (row) => (
                            <Badge color={row.leftCount === row.rightCount ? 'green' : void 0}>
                                {row.leftCount}/{row.rightCount}
                            </Badge>
                        ),
                    },
                    {
                        accessor: 'action',
                        title: '在该字典组基础上引入',
                        render: (row) => (
                            <Button size="xs" onClick={() => useSelectedDictGroup(row)}>
                                使用
                            </Button>
                        ),
                    },
                ]}
                rowExpansion={{
                    content: ({ record }) => {
                        const groupData = props.localDictCacheData[record.code]

                        const unmatchedDictList = props.toAddDictList.filter(
                            (item) =>
                                !record.matched.some((matchedItem) =>
                                    isSameDictItem(item, matchedItem),
                                ),
                        )
                        return (
                            <ul className="px-4 py-2">
                                {groupData.children.map((item) => (
                                    <li
                                        key={item.code}
                                        className={
                                            record.matched.includes(item)
                                                ? 'text-[#0052d9] font-bold'
                                                : void 0
                                        }
                                    >
                                        {item.code} - {item.text}
                                    </li>
                                ))}

                                {unmatchedDictList.length > 0 && (
                                    <>
                                        <Divider label="未匹配的字典项" />
                                        {unmatchedDictList.map((item) => (
                                            <li key={item.code} className="text-red font-bold">
                                                {item.code} - {item.text}
                                            </li>
                                        ))}
                                    </>
                                )}
                            </ul>
                        )
                    },
                }}
            />
        </div>
    )
}

type ListItem = Partial<LocalDictItem>
const BASE_SEPARATOR = ['、', '，', ',', '；', ';']

export default function ResolveCopyDictContentModal(
    props: ModalConfirmOptionsOrProps<ResolvedDictResult> & {
        localDictCacheData: Record<string, LocalDictGroup>
    },
) {
    const [content, setContent] = useState('')
    const [separatorType, setSeparatorType] = useState('line')
    const [separator, setSeparator] = useState('')
    const [valueSeparator, setValueSeparator] = useState(':')
    const [hasValueSeparator, setHasValueSeparator] = useState(false)

    function assignContent(val: string) {
        setContent(val)
        if (val) {
            // 没有使用自定义分割符，根据输入内容判断后续可能使用的分割符
            // 判断上面的数量最大一项
            const separatorCount: [string, number][] = BASE_SEPARATOR.map((item) => [
                item,
                val.split(item).length,
            ])
            const maxItem = separatorCount.reduce((prev, curr) => (prev[1] > curr[1] ? prev : curr))
            if (maxItem[1] < 2) {
                return
            }

            if (separatorType === 'line') {
                setSeparator(maxItem[0])

                // 判断内容是否包含码值，并且有合适的分割符则直接切换
                if (!val.includes('\n') && separator !== '') {
                    setSeparatorType('custom')
                }
            }

            if (!hasValueSeparator && val.includes(separator)) {
                setValueSeparator(maxItem[0])
            }
        }
    }

    const listItem = useMemo(() => {
        const finalContext = content.trim()
        if (!finalContext) {
            return []
        }
        return finalContext.split(separatorType === 'line' ? '\n' : separator).map((item) => {
            if (!hasValueSeparator) {
                const text = item.trim()
                return {
                    text,
                }
            }
            const [code, text] = item.split(valueSeparator, 2)
            return {
                code: (code || '').trim(),
                text: (text || '').trim(),
            }
        })
    }, [content, separatorType, separator, hasValueSeparator, valueSeparator])

    useEffect(() => {
        props.onConfirm(() => {
            const dictList = listItem
            const result = findSimilarGroupList(
                props.localDictCacheData,
                listItem,
                MatchMode.NonLimit,
            )

            if (result.length <= 0) {
                return Promise.resolve<ResolvedDictResult>({
                    group: null,
                    dictList,
                })
            }

            return new Promise<ResolvedDictResult>((resolve, reject) => {
                showConfirmModal<ResolvedDictResult>((options) => ({
                    size: 'max(40vw, 600px)',
                    title: '字典匹配',
                    labels: {
                        confirm: '确定',
                        cancel: '忽略匹配，直接引入',
                    },
                    confirmProps: { className: 'hidden!' },
                    children: (
                        <DictMatchTableModal
                            {...options}
                            localDictCacheData={props.localDictCacheData}
                            toAddDictList={listItem}
                        />
                    ),
                }))
                    .then((result) => {
                        resolve(result)
                    })
                    .catch((type) => {
                        console.debug('modal xxxxxxxxxxxxxxx catch', type)
                        if (type === 'cancel') {
                            resolve({
                                group: null,
                                dictList,
                            })
                        } else {
                            reject(type)
                        }
                    })
            })
        })
    }, [listItem])

    return (
        <form>
            <Radio.Group
                size="xs"
                label="文本分割符"
                value={separatorType}
                onChange={setSeparatorType}
            >
                <Group mt="xs">
                    <Radio value="line" label="换行符\n" size="xs" />
                    <Group align="center">
                        <Radio value="custom" size="xs" />
                        <TextInput
                            value={separator}
                            size="xs"
                            inputWrapperOrder={['label', 'input', 'description']}
                            onChange={(e) => setSeparator(e.target.value)}
                            disabled={separatorType !== 'custom'}
                            description="自定义文本分隔符"
                        />
                    </Group>
                </Group>
            </Radio.Group>

            <Group align="center" className="mt-4">
                <Checkbox
                    size="xs"
                    checked={hasValueSeparator}
                    onChange={(e) => setHasValueSeparator(e.target.checked)}
                    label="是否提供码值"
                />
                <TextInput
                    size="xs"
                    inputWrapperOrder={['label', 'input', 'description']}
                    value={valueSeparator}
                    onChange={(e) => setValueSeparator(e.target.value)}
                    disabled={!hasValueSeparator}
                    description="码值与文本之间分隔符"
                />
            </Group>

            <Textarea
                className="mt-4"
                size="xs"
                placeholder="拷贝Word复制内容至此"
                inputWrapperOrder={['label', 'input', 'description']}
                value={content}
                autosize
                minRows={5}
                maxRows={5}
                description={
                    <span>
                        共{listItem.length}个码值：{JSON.stringify(listItem)}
                    </span>
                }
                onChange={(e) => assignContent(e.target.value)}
            />
        </form>
    )
}
