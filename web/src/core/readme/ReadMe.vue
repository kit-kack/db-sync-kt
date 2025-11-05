<template>
    <t-tabs v-model="tabIndex" placement="left">
        <t-tab-panel
            v-for="doc in docList"
            :label="doc.name"
            :value="doc.name"
            :key="doc.name"
            class="rule-pane"
        >
            <div class="desc-container">
                <div class="alias-list">
                    <t-tag v-for="alias in doc.alias" size="small" :key="alias">{{ alias }}</t-tag>
                </div>
                <p class="description" v-html="doc.description"></p>
            </div>

            <div
                :style="{
                    height: doc.code.split('\n').length * 30 + 'px',
                }"
            >
                <CodeEditor language="yaml" readonly :value="doc.code" />
            </div>
        </t-tab-panel>
    </t-tabs>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { docList } from '@/core/readme/rule-doc'
import CodeEditor from '@/core/components/CodeEditor.vue'

const tabIndex = ref<string>(docList[0]!.name)
</script>

<style scoped lang="scss">
.rule-pane {
    .desc-container {
        margin-top: 8px;
        margin-left: 16px;
    }
    .alias-list {
        display: flex;
        gap: 4px;
    }

    pre {
        background-color: #262729;
        color: #cccccc;
        border-radius: 4px;
        padding: 8px;
    }
}
</style>
