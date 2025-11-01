<template>
    <div style="height: 60vh" class="scene-file-lookup-container">
        <t-tabs v-if="finalContentTabList.length > 1" v-model="tabIndex" style="height: 100%">
            <t-tab-panel
                style="height: 100%"
                v-for="tab in finalContentTabList"
                :value="tab.title"
                :label="tab.title"
                :destroy-on-hide="false"
            >
                <CodeEditor :value="tab.content" language="sql" />
            </t-tab-panel>
        </t-tabs>
        <CodeEditor v-else :value="content" language="sql" />
    </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import CodeEditor from '@/core/components/CodeEditor.vue'

const props = defineProps<{
    content: string
}>()

const tabIndex = ref('过滤后')

const finalContentTabList = computed(() => {
    const list = props.content.split(
        '\n\n------------------------ 过滤后文本 ------------------------\n\n\n',
    )
    if (list.length === 2) {
        return [
            {
                title: '原始',
                content: props.content,
            },
            {
                title: '过滤后',
                content: list[1],
            },
        ]
    }
    return []
})
</script>

<style scoped lang="scss">
.scene-file-lookup-container {
    :deep(.t-tabs__content) {
        height: 100%;
    }
}
</style>
