<template>
    <t-textarea
        v-model="result"
        placeholder="将Ai的解析结果粘贴到这里"
        :autosize="{ minRows: 10, maxRows: 10 }"
    />
</template>

<script lang="ts" setup>
import { onMounted, ref } from 'vue'
import { type AiPromptProps } from './store'
import type { ModalConfirmOptionsOrProps } from '@/utils/showModal'

const result = ref('')

const props = defineProps<ModalConfirmOptionsOrProps<void> & AiPromptProps>()

onMounted(() => {
    props.onConfirm(async () => {
        props.process(result.value)
    })
})
</script>

<style></style>
