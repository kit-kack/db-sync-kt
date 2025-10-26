<template>
    <main id="outline-container">
        <template v-if="currentScene && $scene.id !== ''">
            <scene :current-scene-name="currentScene" :key="currentScene" />
        </template>
        <template v-else>
            <t-space size="large" align="center">
                <scene-select home />
            </t-space>
        </template>

        <div
            v-if="$isAdminMode && manualShowVisitMode"
            style="position: fixed; bottom: 10px; right: 10px"
        >
            <t-tag
                theme="warning"
                size="large"
                variant="light"
                closable
                @close="manualShowVisitMode = false"
                >管理员模式</t-tag
            >
        </div>
    </main>
</template>

<script setup lang="ts">
import { useSessionStorage } from '@vueuse/core'
import { $scene } from '@/store/scene'
import Scene from '@/core/Scene.vue'
import SceneSelect from '@/core/components/SceneSelect.vue'
import { ref } from 'vue'
import { $isAdminMode } from '@/store/visit.ts'

const currentScene = useSessionStorage<string>('currentScene', '')
const manualShowVisitMode = ref<boolean>(true)
</script>

<style scoped lang="scss">
#outline-container {
    height: 100vh;
    margin: 0 auto;
    width: calc(1200 / 1700 * 100%);

    display: flex;
    justify-content: center;
    align-items: center;

    position: relative;
    overflow: hidden;
}
</style>
