<template>
    <t-dropdown
        :options="options"
        :minColumnWidth="280"
        @click="openModuleCodeDialog"
        trigger="click"
    >
        <t-button variant="text" shape="circle">
            <template #icon>
                <RiSpaceShipLine size="16" />
            </template>
        </t-button>
    </t-dropdown>
    <t-dialog
        v-model:visible="showModuleCodeDialog"
        width="40vw"
        :destroy-on-close="true"
        :close-btn="false"
        confirm-btn="保存"
        @confirm="saveModuleCode"
    >
        <template #header> {{ nowShowModule.key }} - {{ nowShowModule.desc }} </template>
        <CodeEditor
            :language="nowShowModule.language"
            v-model:value="nowShowModule.code"
            class="h-[50vh]!"
        />
    </t-dialog>
</template>

<script lang="ts" setup>
import { computed, ref, toValue } from 'vue'
import type { ModuleConfig } from '../type'
import type { DropdownOption } from 'tdesign-vue-next'
import CodeEditor from '@/core/components/CodeEditor.vue'
import { RiSpaceShipLine } from '@remixicon/vue'
import { $axios } from '@/utils/init-axios'
import { $module, $scene } from '@/store/scene'

const props = defineProps<{
    moduleList: ModuleConfig[]
}>()

const options = computed(() => {
    return props.moduleList.map((module, index) => ({
        content: module.key + ' - ' + module.desc,
        value: index,
    }))
})

const showModuleCodeDialog = ref(false)
const nowShowModule = ref<ModuleConfig>({
    code: '',
    language: '',
    desc: '',
    key: '',
})

function openModuleCodeDialog(item: DropdownOption) {
    nowShowModule.value = props.moduleList[item.value as number]!
    nowShowModule.value.code = ''

    $axios
        .post('/api/template/view', {
            sceneId: toValue($scene).id,
            parentKey: toValue($module),
            ...nowShowModule.value,
        })
        .then((res) => {
            if (res.data) {
                nowShowModule.value = res.data
            }
            showModuleCodeDialog.value = true
        })
}

function saveModuleCode() {
    $axios
        .post('/api/template/edit', {
            sceneId: toValue($scene).id,
            parentKey: toValue($module),
            ...nowShowModule.value,
        })
        .then((res) => {
            console.log(res.data, 'xx')
            showModuleCodeDialog.value = false
        })
}
</script>

<style></style>
