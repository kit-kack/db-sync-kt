<template>
    <t-dropdown max-column-width="200" trigger="click" :disabled="!$ai.url">
        <t-button theme="default" class="ai-btn">
            <template #icon>
                <RiMessageAi3Line size="16" />
            </template>
            &nbsp;{{ feature }}
            <template #suffix> <t-icon name="chevron-down" size="16" /></template>
        </t-button>
        <t-dropdown-menu>
            <t-dropdown-item @click="editAiConfig">
                <template #prefix-icon>
                    <CacheableIco :url="$ai.url">
                        <RiAiGenerate2Line size="16" />
                    </CacheableIco>
                </template>
                跳转至AI平台
            </t-dropdown-item>
            <t-dropdown-item @click="resolve">
                <template #prefix-icon> <RiQuillPenAiLine size="16" /> </template>
                解析结果
            </t-dropdown-item>
        </t-dropdown-menu>
    </t-dropdown>
    <t-dialog v-model:visible="visible" header="解析结果" confirm-btn="解析" @confirm="confirm">
        <t-textarea
            v-model="result"
            placeholder="将Ai的解析结果粘贴到这里"
            :autosize="{ minRows: 10, maxRows: 10 }"
        />
    </t-dialog>
</template>

<script lang="ts" setup>
import { RiAiGenerate2Line, RiMessageAi3Line, RiQuillPenAiLine } from '@remixicon/vue'
import { $ai, type AiPromptProps } from './store'
import { ref } from 'vue'
import { useCopyAction } from '@/hooks/useCopyAction'
import { NotifyPlugin } from 'tdesign-vue-next/es/notification/plugin'
import CacheableIco from '@/components/CacheableIco.vue'

const props = defineProps<AiPromptProps>()

const visible = ref(false)
const result = ref('')

declare global {
    interface Window {
        openedAiWindow: WindowProxy | null
    }
}

function editAiConfig() {
    const prompt = $ai.value.prompt[props.feature] || props.prompt.default
    const finalPrompt = props.produce(prompt)
    useCopyAction().copy(finalPrompt)

    const url = $ai.value.url
    let finalUrl = url
    if (!url.includes('{{prompt}}')) {
        NotifyPlugin.info({
            title: '提示词已复制',
            content: '请手动粘贴至AI平台',
            placement: 'bottom-right',
        })
    } else {
        finalUrl = url.replace('{{prompt}}', encodeURIComponent(finalPrompt))
        if (url.length > 1000) {
            NotifyPlugin.info({
                title: '提示词已复制',
                content: '由于参数过长请手动粘贴至AI平台',
                placement: 'bottom-right',
            })
            finalUrl = url
        }
    }
    const openedAiWindow = window.open(finalUrl, 'ai_' + url, 'popup=true,width=800,height=600')
    if (window.openedAiWindow != null && window.openedAiWindow != openedAiWindow) {
        window.openedAiWindow.close()
    }
    window.openedAiWindow = openedAiWindow
}

function resolve() {
    result.value = ''
    visible.value = true
}

function confirm() {
    props.process(result.value)
    visible.value = false
}
</script>

<style></style>
