<template>
    <div style="height: 60vh" class="scene-file-lookup-container">
        <t-tabs v-if="finalContentTabList.length > 1" v-model="tabIndex" style="height: 100%">
            <t-tab-panel
                style="height: 100%"
                v-for="tab in finalContentTabList"
                :value="tab.title"
                :label="tab.title"
                :key="tab.title"
                :destroy-on-hide="false"
            >
                <CodeEditor :value="tab.content" language="sql" />
            </t-tab-panel>
        </t-tabs>
        <CodeEditor v-else :value="content" language="sql" />
        <t-space class="lookup-btn-group">
            <t-button variant="outline" shape="circle" size="large" @click="copySqlContent">
                <template #icon>
                    <copy-icon
                        :fill-color="'transparent'"
                        :stroke-color="'currentColor'"
                        :stroke-width="2"
                    />
                </template>
            </t-button>
            <scene-file-down-action v-if="props.filename" :filename="props.filename" detail />
        </t-space>
    </div>
</template>

<script setup lang="ts">
import { computed, ref, toValue } from 'vue'
import CodeEditor from '@/components/CodeEditor.vue'
import { CopyIcon } from 'tdesign-icons-vue-next'
import SceneFileDownAction from '@/core/composite/FileDownAction.vue'
import { useCopyAction } from '@/hooks/useCopyAction.ts'

const props = defineProps<{
    content: string
    filename?: string
}>()
const tabIndex = ref('过滤后')

const finalContentTabList = computed(() => {
    const list = props.content.split(
        '\n\n------------------------ 过滤后文本 ------------------------\n\n\n',
    )
    const result = [
        {
            title: '原始',
            content: props.content,
        },
    ]
    if (list.length === 2) {
        result.push({
            title: '过滤后',
            content: list[1]!,
        })
    }
    return result
})

const { copy } = useCopyAction()
function copySqlContent() {
    const content =
        finalContentTabList.value.find((f) => f.title === toValue(tabIndex)) ||
        finalContentTabList.value[0]
    copy(content!.content)
}
</script>

<style scoped lang="scss">
.scene-file-lookup-container {
    position: relative;
    :deep(.t-tabs__content) {
        height: 100%;
    }

    .lookup-btn-group {
        position: absolute;
        right: 20px;
        bottom: 20px;
        z-index: 1000;
        padding: 4px 8px;
        border-radius: 4px;

        :deep(.t-button) {
            box-shadow:
                0px 8px 24px rgba(17, 17, 26, 0.1),
                0px 16px 56px rgba(17, 17, 26, 0.1),
                0px 24px 80px rgba(17, 17, 26, 0.1);
        }
    }
}
</style>
