<template>
    <t-form label-align="left">
        <t-form-item label="文本分割符">
            <t-radio-group default-value="line" v-model="separatorType">
                <t-radio value="line">换行符\n</t-radio>
                <t-radio value="custom">
                    <t-input
                        :disabled="separatorType !== 'custom'"
                        v-model="separator"
                        tips="自定义文本分隔符"
                    />
                </t-radio>
            </t-radio-group>
        </t-form-item>
        <t-form-item label="是否提供码值">
            <t-checkbox v-model="hasValueSeparator">
                <t-input
                    :disabled="!hasValueSeparator"
                    v-model="valueSeparator"
                    tips="码值与文本之间分隔符"
            /></t-checkbox>
        </t-form-item>
        <t-textarea
            placeholder="拷贝Word复制内容至此"
            v-model="content"
            autofocus
            :autosize="{ minRows: 5, maxRows: 5 }"
        >
            <template #tips>
                <t-typography-paragraph ellipsis
                    >共{{ listItem.length }}个码值：{{ listItem }}</t-typography-paragraph
                >
            </template>
        </t-textarea>
    </t-form>
</template>

<script lang="ts" setup>
import { computed, h, onMounted, ref, watch } from 'vue'
import type { LocalDictGroup, LocalDictItem } from '../hooks/useGetDictData'
import { type ModalConfirmOptionsOrProps, showModal } from '@/utils/showModal'
import type { ResolvedDictResult } from '../type'
import { findSimilarGroupList, MatchMode } from '../utils/findSimilarGroupList'
import DictMatchTable from './DictMatchTable.vue'

const content = ref<string>('')
const separatorType = ref<string>('line')
const separator = ref<string>('')
const valueSeparator = ref<string>(':')
const hasValueSeparator = ref<boolean>(false)

const props = defineProps<
    ModalConfirmOptionsOrProps<ResolvedDictResult> & {
        localDictCacheData: Record<string, LocalDictGroup>
    }
>()

type ListItem = Partial<LocalDictItem>

const listItem = computed<ListItem[]>(() => {
    const finalContext = content.value.trim()
    if (!finalContext) {
        return []
    }
    return finalContext
        .split(separatorType.value === 'line' ? '\n' : separator.value)
        .map((item) => {
            if (!hasValueSeparator.value) {
                const text = item.trim()
                return {
                    text,
                }
            }
            const [code, text] = item.split(valueSeparator.value, 2)
            return {
                code: (code || '').trim(),
                text: (text || '').trim(),
            }
        })
})

const BASE_SEPARATOR = ['、', '，', ',', '；', ';']

watch(content, (val) => {
    if (val && separatorType.value === 'line') {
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
        separator.value = maxItem[0]

        // 判断内容是否包含码值，并且有合适的分割符则直接切换
        if (!val.includes('\n') && separator.value !== '') {
            separatorType.value = 'custom'
        }
    }
})

onMounted(() => {
    props.onConfirm(() => {
        const dictList = listItem.value
        const result = findSimilarGroupList(props.localDictCacheData, dictList, MatchMode.NonLimit)

        if (result.length <= 0) {
            return Promise.resolve({
                group: null,
                dictList,
            })
        }

        return showModal<ResolvedDictResult>((options) => {
            return {
                width: 'max(40vw, 600px)',
                header: '字典匹配',
                cancelBtn: '忽略匹配，直接引入',
                confirmBtn: null,
                body: () =>
                    h(DictMatchTable, {
                        localDictCacheData: props.localDictCacheData,
                        toAddDictList: dictList,
                        ...options,
                    }),
            }
        }).catch((type) => {
            if (type === 'cancel') {
                return Promise.resolve({
                    group: null,
                    dictList,
                })
            }
            return Promise.reject(type)
        })
    })
})
</script>

<style></style>
