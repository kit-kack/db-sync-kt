<template>
    <ModuleBase>
        <template #float-action>
            <t-popup content="重置">
                <t-button
                    variant="text"
                    shape="circle"
                    theme="danger"
                    :disabled="!(hasDictListChanged || hasDictGroupChanged)"
                    @click="resetAll"
                >
                    <template #icon>
                        <RiResetLeftLine size="16" />
                    </template>
                </t-button>
            </t-popup>
            <t-popup content="生成">
                <t-button
                    variant="text"
                    shape="circle"
                    theme="success"
                    :disabled="!hasDictListChanged"
                >
                    <template #icon>
                        <RiPlayCircleLine size="16" />
                    </template>
                </t-button>
            </t-popup>
            <t-popup content="解析WORD复制内容">
                <t-button
                    variant="text"
                    shape="circle"
                    theme="primary"
                    @click="showResolveCopyDictContentDialogVisible = true"
                >
                    <template #icon>
                        <RiFileWord2Line size="16" />
                    </template>
                </t-button>
            </t-popup>
        </template>
        <template #center-status>
            <div>test center status</div>
        </template>
        <template #default>
            <t-layout class="p-2.5!">
                <t-header>
                    <t-form>
                        <t-space class="w-full">
                            <t-form-item label="字典名称">
                                <t-input
                                    placeholder="请输入字典名称"
                                    v-model="nowDictObj.dictName"
                                    class="w-[50%]"
                                />
                            </t-form-item>
                            <t-form-item label="字典编码">
                                <t-input
                                    placeholder="请输入字典编码"
                                    v-model="nowDictObj.dictCode"
                                    class="w-[50%]"
                                />
                            </t-form-item>
                        </t-space>
                    </t-form>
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
                        maxHeight="60vh"
                    >
                        <template #drag-handle>
                            <RiDraggable class-name="drag-handle" />
                        </template>
                        <template #sort-title>
                            <div>
                                排序-
                                <t-input-number
                                    theme="column"
                                    v-model="rule.sort.increment"
                                ></t-input-number>
                            </div>
                        </template>
                        <template #action="{ rowIndex }">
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
                        <template
                            #[name]="{ row, rowIndex }"
                            v-for="name in ['sort', 'code', 'text']"
                            :key="name + '_' + rowIndex"
                        >
                            <t-input
                                :key="name + '_' + rowIndex"
                                :value="row[name]"
                                :status="row.state[name]"
                                :type="name === 'sort' ? 'number' : 'text'"
                                @change="
                                    (val) => modifyRowValue(rowIndex, name as keyof DictItem, val)
                                "
                                class="bg-transparent"
                                input-class="bg-transparent"
                            >
                                <template #tips>
                                    <template v-if="row.state[name] === 'warning'">
                                        <t-space align="center" size="small">
                                            <RiRestartLine size="12" />
                                            <b>{{ row.origin[name] }}</b>
                                        </t-space>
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
                        </template>
                    </t-table>
                    <t-button @click="addNewRow">新增</t-button>
                </t-content>
            </t-layout>
        </template>
        <template #right-action>
            <div>test right action</div>
        </template>
    </ModuleBase>
    <t-dialog
        dialogClassName="w-[30vw]!"
        v-model:visible="showResolveCopyDictContentDialogVisible"
        header="解析WORD复制内容"
        @confirm="handleResolveCopyDictContent"
    >
        <ResolveCopyDictContent ref="resolveCopyDictContentRef" />
    </t-dialog>
</template>

<script setup lang="ts">
import ModuleBase from '@/modules/ModuleBase.vue'
import { type ComponentInstance, onMounted, ref, toValue, useTemplateRef } from 'vue'
import {
    RiArrowGoBackLine,
    RiDeleteBin6Line,
    RiDraggable,
    RiFileWord2Line,
    RiPlayCircleLine,
    RiResetLeftLine,
    RiRestartLine,
} from '@remixicon/vue'
import type { DictItem, EnhancedDictItem } from './type.ts'
import { type PrimaryTableCol } from 'tdesign-vue-next'
import { useEnhancedDictList } from './hooks/useEnhancedDictList'
import { useDictGenerateRule } from './hooks/useDictGenerate.ts'
import ResolveCopyDictContent from './components/ResolveCopyDictContent.vue'

const columns: Array<PrimaryTableCol<EnhancedDictItem>> = [
    {
        colKey: 'drag-handle',
        title: '',
        width: 10,
        className: 'drag-handle',
    },
    {
        colKey: 'sort',
        title: 'sort-title',
        // type-slot-name 会被用于自定义单元格的插槽名称
        cell: 'type-slot-name',
        width: 40,
    },
    {
        colKey: 'code',
        title: 'code-title',
        width: 120,
    },
    {
        colKey: 'text',
        title: '3',
        width: 120,
    },
    {
        colKey: 'action',
        title: '操作',
        width: 20,
    },
]

const {
    nowDictObj,
    enhancedDictList,
    switchDictGroupData,
    modifyRowValue,
    resetRowValue,
    deleteRow,
    resetAll,
    handleTableDataChange,
    hasDictListChanged,
    hasDictGroupChanged,
} = useEnhancedDictList()
const { rule, addNewRow, addNewRowList } = useDictGenerateRule(nowDictObj)

// --------------------- 解析WORD复制内容 ---------------------
const showResolveCopyDictContentDialogVisible = ref(false)
const resolveCopyDictContentRef = useTemplateRef<ComponentInstance<typeof ResolveCopyDictContent>>(
    'resolveCopyDictContentRef',
)

function handleResolveCopyDictContent() {
    const contentRef = toValue(resolveCopyDictContentRef)
    if (contentRef) {
        const list = contentRef.getListItem()
        addNewRowList(list)
    }
    showResolveCopyDictContentDialogVisible.value = false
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
    switchDictGroupData(test)
})
</script>
