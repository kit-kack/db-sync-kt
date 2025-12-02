<template>
    <t-dropdown
        trigger="click"
        :minColumnWidth="280"
        @click="doClickDownFileOption"
        :options="fileDownloadNameList"
    >
        <t-button :variant="detail ? 'outline' : 'text'" shape="circle" size="large">
            <download-icon
                :fill-color="'transparent'"
                :stroke-color="'currentColor'"
                :stroke-width="2"
        /></t-button>
    </t-dropdown>
</template>
<script setup lang="ts">
import { DownloadIcon } from 'tdesign-icons-vue-next'
import { computed, inject } from 'vue'

const props = defineProps<{
    filename: string
    detail?: boolean
}>()
type FileDownloadOption = {
    content: string
    value: string
}
const fileDownloadNameList = computed<FileDownloadOption[]>(() => {
    // 分析filename 格式为 [yyyy-MM-dd]-(identifier)-[kind].sql
    const list = props.filename.split('-')
    let result: string[]
    if (list.length !== 5) {
        result = [props.filename]
    } else {
        const date = list[0] + '-' + list[1] + '-' + list[2]
        result = [`${list[4]}`, `${date}.sql`, `${date}-${list[4]}`, props.filename]
    }
    return result.map((f) => ({
        content: f,
        value: f,
    }))
})
const downloadFile = inject('downloadFile') as (filename: string, alias?: string) => void

function doClickDownFileOption(option: FileDownloadOption) {
    downloadFile(props.filename, option.value)
}
</script>
