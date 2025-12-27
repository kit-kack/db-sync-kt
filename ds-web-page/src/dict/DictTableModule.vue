<template>
    <ModuleBase :group="ALL_GROUPS.DICT_GEN">
        <template #float-action>
            <t-popup content="重置">
                <t-button variant="text" shape="circle" theme="danger" @click="resetAll">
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
                    :disabled="!hasDictData || generateLoading"
                    :loading="generateLoading"
                    @click="generateSql"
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
                    @click="showResolveCopyDictContentDialog"
                >
                    <template #icon>
                        <RiFileWord2Line size="16" />
                    </template>
                </t-button>
            </t-popup>
        </template>
        <template #default>
            <t-layout class="p-2.5! dict-table-container">
                <t-header>
                    <t-form>
                        <t-space class="w-full">
                            <t-form-item label="字典编码">
                                <t-auto-complete
                                    :options="localDictCacheGroupOptionList"
                                    placeholder="请输入字典编码"
                                    class="w-[50%]"
                                    v-model="nowDictGroup.code"
                                    @select="onSelectGroupCode"
                                />
                            </t-form-item>
                            <t-form-item label="字典名称">
                                <t-input
                                    placeholder="请输入字典名称"
                                    v-model="nowDictGroup.name"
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
                        :dragSortOptions="{
                            handle: '.drag-handle',
                        }"
                        @drag-sort="handleTableDataChange"
                        cell-empty-content="-"
                        maxHeight="60vh"
                        footerAffixedBottom="true"
                    >
                        <template #drag-handle>
                            <RiDraggable class-name="drag-handle" />
                        </template>

                        <template #title-sort>
                            <span>排序</span>
                            <t-button variant="text" size="small" @click="genSortAsc">
                                <template #icon>
                                    <RiSortNumberAsc size="16" color="#929292" />
                                </template>
                            </t-button>
                        </template>

                        <template #title-code>
                            <span>码值</span>

                            <t-dropdown max-column-width="200" trigger="click">
                                <t-button theme="default" variant="text" size="small">
                                    <template #icon>
                                        <RiMessageAi3Line size="16" />
                                    </template>
                                    &nbsp;{{ aiPrompt.feature }}
                                    <template #suffix>
                                        <t-icon name="chevron-down" size="16"
                                    /></template>
                                </t-button>

                                <t-dropdown-menu>
                                    <t-dropdown-item @click="genNumCodeAsc" divider>
                                        <template #prefix-icon>
                                            <RiSortNumberAsc size="16" />
                                        </template>
                                        数字递增
                                    </t-dropdown-item>
                                    <t-dropdown-item @click="openAiWindow" :disabled="!$ai.url">
                                        <template #prefix-icon>
                                            <CacheableIco :url="$ai.url">
                                                <RiAiGenerate2Line size="16" />
                                            </CacheableIco>
                                        </template>
                                        AI{{ aiPrompt.feature }}
                                    </t-dropdown-item>
                                    <t-dropdown-item @click="openResolveAiResultModal">
                                        <template #prefix-icon>
                                            <RiQuillPenAiLine size="16" />
                                        </template>
                                        解析AI结果
                                    </t-dropdown-item>
                                </t-dropdown-menu>
                            </t-dropdown>
                        </template>

                        <template #action="{ rowIndex }">
                            <t-space align="center">
                                <t-button
                                    shape="circle"
                                    variant="text"
                                    @click="() => addNewRow(null, rowIndex + 1)"
                                >
                                    <template #icon>
                                        <RiAddLine size="16" />
                                    </template>
                                </t-button>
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
                                borderless
                                :type="name === 'sort' ? 'number' : 'text'"
                                @change="
                                    (val) =>
                                        modifyRowValue(rowIndex, name as keyof LocalDictItem, val)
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
                                                name as keyof LocalDictItem,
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

                        <template #empty>
                            <t-button
                                theme="default"
                                variant="text"
                                class="h-[50px]!"
                                @click="addNewRow"
                                block
                            >
                                <template #icon>
                                    <RiAddLine size="16" />
                                </template>
                                新增一行数据
                            </t-button>
                        </template>
                    </t-table>
                </t-content>
            </t-layout>
        </template>
        <template #right-action>
            <t-tooltip content="刷新本地字典缓存">
                <t-button
                    :loading="dataLoading"
                    variant="text"
                    theme="default"
                    @click="refreshDictData"
                >
                    <template #icon>
                        <RiDownloadCloudLine size="16" />
                    </template>
                    &nbsp;{{ formatTime(localDictCacheTime) }}
                </t-button>
            </t-tooltip>
        </template>
        <template #corner-action>
            <AiConfigButton v-bind="aiPrompt" />
        </template>
    </ModuleBase>
</template>

<script setup lang="ts">
import ModuleBase from '@/modules/ModuleBase.vue'
import { computed, h, toRaw } from 'vue'
import {
    RiAddLine,
    RiAiGenerate2Line,
    RiArrowGoBackLine,
    RiDeleteBin6Line,
    RiDownloadCloudLine,
    RiDraggable,
    RiFileWord2Line,
    RiMessageAi3Line,
    RiPlayCircleLine,
    RiQuillPenAiLine,
    RiResetLeftLine,
    RiRestartLine,
    RiSortNumberAsc,
} from '@remixicon/vue'
import { type EnhancedDictItem, type ResolvedDictResult } from './type.ts'
import { useEnhancedDictList } from './hooks/useEnhancedDictList'
import { useDictGenerateRule } from './hooks/useDictGenerate.ts'
import ResolveCopyDictContent from './components/ResolveCopyDictContent.vue'
import { type LocalDictItem, useGetDictData } from './hooks/useGetDictData.ts'
import { formatTime } from '@/utils/misc.ts'
import { showModal } from '@/utils/showModal.ts'
import { MessagePlugin, type PrimaryTableCol } from 'tdesign-vue-next'
import SqlLookupModal from '@/core/composite/SqlLookupModal.vue'
import { useScriptAction } from '@/modules/hooks/useScriptAction.ts'
import { ALL_GROUPS } from '@/modules/all-groups.ts'
import DEFAULT_GEN_DIC_CODE_PROMPT from './prompt.txt?raw'
import AiConfigButton from '@/ai/AiConfigButton.vue'
import { $ai, type AiPromptProps } from '@/ai/store.ts'
import { useAiAction } from '@/ai/hooks/useAiAction.ts'

// --------------------- 本地或远程字典数据加载 ---------------------
const { dataLoading, localDictCacheTime, localDictCacheData, refreshDictData } = useGetDictData()

const localDictCacheGroupOptionList = computed(() => {
    const list = Object.values(localDictCacheData.value).map((group) => ({
        text: group.code,
        label: group.code + ' - ' + group.name,
    }))
    // 需要按字母排序
    list.sort((a, b) => (a.text && b.text ? a.text.localeCompare(b.text) : 0))
    return list
})

const columns: Array<PrimaryTableCol<EnhancedDictItem>> = [
    {
        colKey: 'drag-handle',
        title: '',
        width: 10,
        className: 'drag-handle',
    },
    {
        colKey: 'sort',
        title: 'title-sort',
        width: 40,
    },
    {
        colKey: 'code',
        title: 'title-code',
        width: 120,
    },
    {
        colKey: 'text',
        title: '文本',
        width: 120,
    },
    {
        colKey: 'action',
        title: '操作',
        width: 30,
    },
]

const {
    nowDictGroup,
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
const { addNewRow, addNewRowList } = useDictGenerateRule(nowDictGroup)
const hasDictData = computed(() => {
    return (
        nowDictGroup.value.name !== '' &&
        nowDictGroup.value.code !== '' &&
        enhancedDictList.value.length > 0
    )
})

function onSelectGroupCode(gcode: string) {
    const groupData = localDictCacheData.value[gcode]!
    switchDictGroupData(groupData)
}

// --------------------- 解析WORD复制内容 ---------------------
function showResolveCopyDictContentDialog() {
    showModal<ResolvedDictResult>((options) => {
        return {
            width: '30vw',
            header: '解析WORD复制内容',
            confirmBtn: '确定',
            onCancel: () => {},
            body: () =>
                h(ResolveCopyDictContent, {
                    ...options,
                    localDictCacheData: localDictCacheData.value,
                }),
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
const { loading: generateLoading, execute } = useScriptAction(ALL_GROUPS.DICT_GEN.lookups.GEN_SQL)
function generateSql() {
    execute({
        data: toRaw(nowDictGroup.value),
    }).then((result) => {
        if (!result) {
            MessagePlugin.warning('生成SQL为空')
            return
        }
        showModal(() => {
            return {
                width: 'max(50vw, 600px)',
                header: '生成SQL',
                confirmBtn: null,
                cancelBtn: '关闭',
                closeOnOverlayClick: false,
                body: () => h(SqlLookupModal, { content: result }),
            }
        })
    })
}

function genNumCodeAsc() {
    const size = Math.max(nowDictGroup.value.children.length / 10, 2)
    nowDictGroup.value.children.forEach((item, index) => {
        item.code = (index + 1).toString().padStart(size, '0')
    })
}

function genSortAsc() {
    nowDictGroup.value.children.forEach((item, index) => {
        item.sort = index + 1
    })
}

// --------------------- AI提示 ---------------------
const aiPrompt: AiPromptProps = {
    feature: '生成码值',
    prompt: {
        default: DEFAULT_GEN_DIC_CODE_PROMPT,
        tips: '内置变量：{{DICT_LIST}} - 码值列表',
    },
    produce(promptTemplate) {
        // 获取所有的中文字典项列表
        const dictList = enhancedDictList.value.map((item) => item.text)
        return promptTemplate.replace('{{DICT_LIST}}', JSON.stringify(dictList))
    },
    process(result) {
        // 解析结果
        try {
            const dictObj = JSON.parse(result)
            console.log(dictObj)
            const newList = [...nowDictGroup.value.children]
            for (const item of newList) {
                if (dictObj[item.text]) {
                    item.code = dictObj[item.text]
                }
            }
            nowDictGroup.value.children = newList
        } catch (e) {
            console.error(e)
            MessagePlugin.error('解析结果失败' + e)
        }
    },
}
const { openAiWindow, openResolveAiResultModal } = useAiAction(aiPrompt)
</script>

<style scoped lang="scss">
.dict-table-container {
    :deep(.t-table__empty) {
        align-items: flex-start;
    }
}
</style>
