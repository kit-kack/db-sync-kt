<template>
    <div ref="editor" class="w-full h-full"></div>
</template>

<script setup lang="ts">
import * as monaco from 'monaco-editor/esm/vs/editor/editor.api'
import 'monaco-editor/esm/vs/editor/contrib/find/browser/findController'
// import 'monaco-editor/esm/vs/editor/contrib/folding/browser/folding'
// import 'monaco-editor/esm/vs/editor/contrib/stickyScroll/browser/stickyScrollContribution'
import 'monaco-editor/esm/vs/editor/contrib/comment/browser/comment'
import 'monaco-editor/esm/vs/basic-languages/yaml/yaml.contribution'
import 'monaco-editor/esm/vs/basic-languages/sql/sql.contribution'
import 'monaco-editor/esm/vs/basic-languages/kotlin/kotlin.contribution'

import { nextTick, onMounted, onUnmounted, useTemplateRef, watch } from 'vue'

const content = defineModel<string>('value')
const editorRef = useTemplateRef<HTMLDivElement>('editor')

let editorInstance: monaco.editor.IStandaloneCodeEditor | null = null

const props = defineProps<{
    language: string
    readonly?: boolean
}>()

watch(
    () => content.value,
    (newContent) => {
        if (!editorInstance || !newContent) {
            return
        }
        const currentValue = editorInstance.getValue()
        if (currentValue !== newContent) {
            editorInstance.setValue(newContent)
        }
    },
)

onMounted(() => {
    nextTick(() => {
        editorInstance = monaco.editor.create(editorRef.value!, {
            value: content.value,
            language: props.language.toLowerCase(),
            theme: 'vs-light',
            readOnly: props.readonly,
            fontSize: window.innerWidth < 1024 ? 14 : 16,
            minimap: { enabled: false },
            automaticLayout: true,
        })
        editorInstance.onDidChangeModelContent(() => {
            const value = editorInstance!.getValue()
            if (content.value !== value) {
                content.value = value
            }
        })
    })
})

onUnmounted(() => {
    if (editorInstance) {
        editorInstance.dispose()
        editorInstance = null
    }
})
</script>

<style scoped lang="scss"></style>
