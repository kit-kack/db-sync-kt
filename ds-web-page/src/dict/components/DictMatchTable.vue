<template>
    <t-radio-group v-model="matchMode">
        <t-radio :value="MatchMode.NonLimit">不限制</t-radio>
        <t-radio :value="MatchMode.CurrentHasNewDict">当前字典项 &ge; 已有字典项</t-radio>
        <t-radio :value="MatchMode.TargetHasUnlistDict">当前字典项 &le; 已有字典项</t-radio>
    </t-radio-group>
    <t-table
        ref="matchedDictTable"
        :columns="matchedDictTableColumns"
        row-key="code"
        :data="finalSimilarGroupList"
        :expanded-row="expandedRow"
        @active-row-action="() => {}"
        :dragSortOptions="{
            handle: '.drag-handle',
        }"
        cell-empty-content="-"
        maxHeight="50vh"
    >
        <template #matched="{ row }: { row: SimilarGroup }">
            <t-tag
                :theme="row.leftCount === row.rightCount ? 'success' : 'warning'"
                variant="light-outline"
            >
                {{ row.leftCount }}/{{ row.rightCount }}
            </t-tag>
        </template>

        <template #action="{ row }: { row: SimilarGroup }">
            <t-button @click="useSelectedDictGroup(row)">使用</t-button>
        </template>
    </t-table>
</template>

<script lang="ts" setup>
import { Divider, type PrimaryTableCol, type TableProps } from 'tdesign-vue-next'
import {
    findSimilarGroupList,
    isSameDictItem,
    MatchMode,
    type SimilarGroup,
} from '../utils/findSimilarGroupList'
import type { LocalDictGroup, LocalDictItem } from '../hooks/useGetDictData'
import { computed, h, ref } from 'vue'
import type { ResolvedDictResult } from '../type'
import type { ModalConfirmOptionsOrProps } from '@/utils/showModal'

const props = defineProps<
    ModalConfirmOptionsOrProps<ResolvedDictResult> & {
        localDictCacheData: Record<string, LocalDictGroup>
        toAddDictList: Partial<LocalDictItem>[]
    }
>()

const matchedDictTableColumns: Array<PrimaryTableCol<SimilarGroup>> = [
    {
        colKey: 'code',
        title: '字典组',
    },
    {
        colKey: 'name',
        title: '字典组名称',
    },
    {
        colKey: 'matched',
        title: '匹配率',
    },
    {
        colKey: 'action',
        title: '在该字典组基础上引入',
    },
]
const matchMode = ref<Parameters<typeof findSimilarGroupList>[2]>(MatchMode.NonLimit)

const expandedRow: TableProps<SimilarGroup>['expandedRow'] = (_, { row }) => {
    const groupData = props.localDictCacheData[row.code]!

    const originalDictList = groupData.children.map((item) =>
        h(
            'li',
            {
                style: row.matched.includes(item) ? { color: '#0052d9', fontWeight: 'bold' } : {},
            },
            item.code + ' - ' + item.text,
        ),
    )

    const unmatchedDictList = props.toAddDictList.filter(
        (item) => !row.matched.some((matchedItem) => isSameDictItem(item, matchedItem)),
    )
    if (unmatchedDictList.length > 0) {
        originalDictList.push(
            h(Divider, { align: 'left' }, '未匹配项'),
            ...unmatchedDictList.map((item) =>
                h(
                    'li',
                    {
                        style: { color: 'red', fontWeight: 'bold' },
                    },
                    (item.code === void 0 ? '<NULL>' : item.code) + ' - ' + item.text,
                ),
            ),
        )
    }

    return h('ul', originalDictList)
}

const finalSimilarGroupList = computed(() =>
    findSimilarGroupList(props.localDictCacheData, props.toAddDictList, matchMode.value),
)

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
</script>

<style></style>
