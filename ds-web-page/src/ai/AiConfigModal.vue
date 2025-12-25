<template>
    <t-form label-align="top">
        <t-form-item label="AI 平台地址">
            <t-auto-complete
                :options="aiUrlList"
                v-model="localAiUrl"
                placeholder="AI URL"
                tips="如果该AI平台支持地址传参，请使用内置变量{{prompt}}"
            />
        </t-form-item>

        <t-form-item :label="'Prompt：' + props.feature">
            <t-textarea
                v-model="localFeaturePrompt"
                placeholder="Prompt"
                :autosize="{ minRows: 10, maxRows: 10 }"
                :tips="props.prompt.tips"
            />
        </t-form-item>
    </t-form>
</template>

<script lang="ts" setup>
import type { ModalConfirmOptionsOrProps } from '@/utils/showModal'
import { onMounted, ref } from 'vue'
import { $ai, type AiPromptProps } from './store'

const props = defineProps<AiPromptProps & ModalConfirmOptionsOrProps<void>>()

const localAiUrl = ref($ai.value.url)
const localFeaturePrompt = ref($ai.value.prompt[props.feature] || props.prompt.default)

const aiUrlList = [
    'https://www.qianwen.com?q={{prompt}}',
    'https://www.doubao.com/chat',
    'https://chat.deepseek.com',
    'https://copilot.microsoft.com',
    'https://yuanbao.tencent.com/chat',
    'https://openai.com/',
]

onMounted(() => {
    props.onConfirm(async () => {
        $ai.value.url = localAiUrl.value
        if (!$ai.value.prompt) {
            $ai.value.prompt = {}
        }
        $ai.value.prompt[props.feature] = localFeaturePrompt.value
    })
})
</script>

<style></style>
