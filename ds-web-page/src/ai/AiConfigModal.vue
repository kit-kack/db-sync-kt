<template>
    <t-form label-align="top">
        <t-form-item label="AI 平台地址">
            <t-auto-complete
                :options="aiUrlList"
                v-model="localAiUrl"
                placeholder="AI URL"
                @blur="freshKeyWhenBlurOrSelect"
                @select="freshKeyWhenBlurOrSelect"
                tips="如果该AI平台支持地址传参，请使用内置变量{{prompt}}"
            >
                <template #prefix-icon>
                    <CacheableIco :url="localAiUrl" :key="key">
                        <RiMessageAi3Line size="16" />
                    </CacheableIco>
                </template>
                <template #option="{ option }">
                    <t-space align="center">
                        <CacheableIco :url="option.text">
                            <RiMessageAi3Line size="16" />
                        </CacheableIco>
                        {{ option.text }}
                    </t-space>
                </template>
            </t-auto-complete>
        </t-form-item>

        <t-form-item>
            <template #label>
                Prompt：{{ props.feature }}
                <t-button
                    variant="text"
                    theme="danger"
                    @click="localFeaturePrompt = props.prompt.default"
                    >重置</t-button
                >
            </template>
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
import type {ModalConfirmOptionsOrProps} from '@/utils/showModal'
import {onMounted, ref} from 'vue'
import {$ai, type AiPromptProps} from './store'
import {RiMessageAi3Line} from '@remixicon/vue'
import CacheableIco from '@/components/CacheableIco.vue'

const props = defineProps<AiPromptProps & ModalConfirmOptionsOrProps<void>>()

const localAiUrl = ref($ai.value.url)
const localFeaturePrompt = ref($ai.value.prompt[props.feature] || props.prompt.default)
const key = ref('')

function freshKeyWhenBlurOrSelect() {
    key.value = localAiUrl.value
}

const aiUrlList = [
    'https://www.qianwen.com?q={{prompt}}',
    'https://www.doubao.com/chat',
    'https://chat.deepseek.com',
    'https://yuanbao.tencent.com/chat',
    'https://chat.z.ai?q={{prompt}}',
    'https://copilot.microsoft.com',
    'https://gemini.google.com/app?hl=zh-CN',
    'https://chatgpt.com?q={{prompt}}'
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
