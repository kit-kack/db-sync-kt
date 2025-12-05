<template>
    <ModuleBase>
        <template #float-action>
            <div>test float action</div>
        </template>
        <template #center-status>
            <div>test center status</div>
        </template>
        <template #default>
            <t-layout>
                <t-header>
                    <t-space>
                        <t-input placeholder="请输入字典名称" v-model="mockDictObj.dictName" />
                        <t-input placeholder="请输入字典编码" v-model="mockDictObj.dictCode" />
                    </t-space>
                </t-header>
                <t-content>
                    <t-table
                        :columns="columns"
                        row-key="id"
                        :data="enhancedDictList"
                        dragSort="row"
                        activeRowType="single"
                        :dragSortOptions="{
                            handle: '.drag-handle',
                        }"
                        @drag-sort="handleTableDataChange"
                        cell-empty-content="-"
                    >
                        <template #drag-handle="{ row, col }">
                            <RiDraggable class-name="drag-handle" />
                        </template>
                        <template #action="{ row, col, rowIndex }">
                            <t-space align="center">
                                <t-button
                                    variant="text"
                                    shape="circle"
                                    @click="deleteRow(rowIndex)"
                                >
                                    <template #icon>
                                        <RiDeleteBin6Line size="16" />
                                    </template>
                                </t-button>
                            </t-space>
                        </template>
                        <!-- <template
                            #[name]="{ row, col, rowIndex }"
                            v-for="name in ['sort', 'code', 'name']"
                        >
                            <t-input
                                :value="row[name]"
                                :status="row.state[name]"
                                @change="
                                    (val) => modifyRowValue(rowIndex, name as keyof DictItem, val)
                                "
                                class="bg-transparent"
                                input-class="bg-transparent"
                            >
                                <template #tips>
                                    <template v-if="row.state[name] === 'warning'">
                                        ※ <b>{{ row.origin[name] }}</b>
                                    </template>
                                </template>

                                <template #suffix-icon v-if="row.state[name] === 'warning'">
                                    <t-button
                                        size="small"
                                        variant="text"
                                        shape="circle"
                                        @click="
                                            resetRowValue(
                                                rowIndex,
                                                name as keyof DictItem,
                                                row.origin,
                                            )
                                        "
                                    >
                                        <template #icon>
                                            <RiArrowGoBackLine size="24" />
                                        </template>
                                    </t-button>
                                </template>
                            </t-input>
                        </template> -->
                    </t-table>
                    <t-button @click="addNewRow">新增</t-button>
                    {{ mockDictObj }}
                    {{ originDictObj }}
                </t-content>
            </t-layout>
        </template>
        <template #right-action>
            <div>test right action</div>
        </template>
    </ModuleBase>
</template>

<script setup lang="tsx">
import ModuleBase from '@/modules/ModuleBase.vue'
import { computed, onMounted, ref, toValue } from 'vue'
import { RiDraggable, RiDeleteBin6Line, RiArrowGoBackLine } from '@remixicon/vue'
import type { DictGroup, DictItem, EnhancedDictItem } from './type'
import {
    Input,
    type DragSortContext,
    type PrimaryTableCol,
    type TableEditableCellConfig,
    type TableRowData,
} from 'tdesign-vue-next'

const commonEditConfig: {
    edit: TableEditableCellConfig<EnhancedDictItem>
    render: PrimaryTableCol<EnhancedDictItem>['render']
} = {
    edit: {
        component: Input,
        props: ({ editedRow, col }) => ({
            status: editedRow.state[col.colKey as keyof DictItem],
        }),
        onEdited: ({ col, row, rowIndex, newRowData }) => {
            console.log('code modify', col, row, rowIndex, newRowData)
            modifyRowValue(
                rowIndex,
                col.colKey as keyof DictItem,
                newRowData[col.colKey as keyof DictItem],
            )
        },
    },
    render: (h, { row, col }) => (
        <t-typography-text theme={row.state?.[col.colKey as keyof DictItem]}>
            {row[col.colKey as keyof DictItem]}
        </t-typography-text>
    ),
}

const columns: Array<PrimaryTableCol<EnhancedDictItem>> = [
    {
        colKey: 'drag-handle',
        title: '',
        width: 10,
        className: 'drag-handle',
    },
    {
        colKey: 'sort',
        title: '1',
        // type-slot-name 会被用于自定义单元格的插槽名称
        cell: 'type-slot-name',
        width: 40,
        ...commonEditConfig,
    },
    {
        colKey: 'code',
        title: '2',
        width: 120,
        ...commonEditConfig,
    },
    {
        colKey: 'name',
        title: '3',
        width: 120,
        ...commonEditConfig,
    },
    {
        colKey: 'action',
        title: '操作',
        width: 20,
    },
]
const test: DictGroup = {
    dictName: 'testDict',
    dictCode: 'testDictCode',
    dictList: [
        {
            id: '1',
            name: 'one',
            code: '1',
            sort: 1,
        },
        {
            id: '2',
            name: 'two',
            code: '2',
            sort: 2,
        },
    ],
}
const originDictObj = ref<DictGroup>(test)

const originDictMap = computed<Record<string, DictItem>>(() => {
    return originDictObj.value.dictList.reduce((prev, cur) => {
        prev[cur.id] = cur
        return prev
    }, {})
})

const mockDictObj = ref<DictGroup>(structuredClone(test))

const enhancedDictList = computed<EnhancedDictItem[]>(() => {
    const dictList = mockDictObj.value.dictList
    return dictList.map((item) => {
        const origin = originDictMap.value[item.id]
        return {
            ...item,
            origin,
            state: {
                name: origin ? (origin.name === item.name ? null : 'warning') : 'success',
                code: origin ? (origin.code === item.code ? null : 'warning') : 'success',
                sort: origin ? (origin.sort === item.sort ? null : 'warning') : 'success',
            },
        }
    }) as EnhancedDictItem[]
})

function modifyRowValue<T extends keyof DictItem>(index: number, colKey: T, value: DictItem[T]) {
    mockDictObj.value.dictList[index]![colKey] = value
}

function resetRowValue<T extends keyof DictItem>(index: number, colKey: T, origin: DictItem) {
    const item = mockDictObj.value.dictList[index]!
    item[colKey] = origin[colKey]!
}

function deleteRow(index: number) {
    mockDictObj.value.dictList.splice(index, 1)
}

function handleTableDataChange({ currentIndex, targetIndex }: DragSortContext<DictItem>) {
    const list = mockDictObj.value.dictList!
    const temp = list[currentIndex]!
    list[currentIndex] = list[targetIndex]!
    list[targetIndex] = temp
}

function addNewRow() {
    mockDictObj.value.dictList.push({
        id: Date.now() + '',
        name: '',
        code: '',
        sort: mockDictObj.value.dictList.length + 1,
    })
}

onMounted(() => {
    const test = {
        dictName: 'testDict',
        dictCode: 'testDictCode',
        dictList: [
            {
                id: '1',
                name: 'one',
                code: '1',
                sort: 1,
            },
            {
                id: '2',
                name: 'two',
                code: '2',
                sort: 2,
            },
        ],
    }
    mockDictObj.value = test
    originDictObj.value = structuredClone(test)
})
</script>
