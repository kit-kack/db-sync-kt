<template>
    <t-tooltip content="AI平台跳转配置">
        <t-button
            variant="text"
            theme="default"
            shape="circle"
            @click="editAiConfig"
            class="ai-btn"
        >
            <template #icon>
                <RiMessageAi3Line size="16" />
            </template>
        </t-button>
        <t-drawer>
            <template #default> AI平台跳转配置 </template>
        </t-drawer>
    </t-tooltip>
</template>

<script lang="ts" setup>
import { showModal } from '@/utils/showModal'
import { h } from 'vue'
import AiConfigModal from './AiConfigModal.vue'
import { RiMessageAi3Line } from '@remixicon/vue'
import type { AiPromptProps } from './store'

const props = defineProps<AiPromptProps>()

function editAiConfig() {
    showModal((options) => ({
        header: 'AI配置',
        width: 'max(50vw,500px)',
        body: () => h(AiConfigModal, { ...options, ...props }),
    }))
}
</script>

<style></style>
