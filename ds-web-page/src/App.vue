<template>
    <main id="outline-container">
        <template v-if="currentScene && $scene.id !== ''">
            <modules-gallery :key="currentScene" />
            <!-- <modules-gallery :current-scene-name="currentScene" :key="currentScene" /> -->
            <!-- <scene :current-scene-name="currentScene" :key="currentScene" /> -->
        </template>
        <template v-else>
            <t-space size="large" align="center">
                <scene-select home />
            </t-space>
        </template>

        <div style="display: inline-block; position: fixed; bottom: 10px; right: 10px">
            <t-button @click="showReadMe = true" variant="text" shape="circle">
                <template #icon
                    ><questionnaire-double-icon
                        :fill-color="'transparent'"
                        :stroke-color="'currentColor'"
                        :stroke-width="2"
                    />
                </template>
            </t-button>
            <t-tag
                theme="warning"
                size="large"
                variant="light"
                closable
                v-if="$isAdminMode && manualShowVisitMode"
                @close="manualShowVisitMode = false"
                >管理员模式</t-tag
            >
        </div>

        <t-dialog v-model:visible="showReadMe" width="60vw" header="规则语法介绍" :footer="false">
            <read-me />
        </t-dialog>
    </main>
</template>

<script setup lang="ts">
import { useSessionStorage } from '@vueuse/core'
import { $scene } from '@/store/scene'
import Scene from '@/core/Scene.vue'
import SceneSelect from '@/core/SceneSelect.vue'
import ModulesGallery from '@/modules/ModuleGallery.vue'
import { ref } from 'vue'
import { $isAdminMode } from '@/store/visit.ts'
import ReadMe from '@/core/readme/ReadMe.vue'
import { QuestionnaireDoubleIcon } from 'tdesign-icons-vue-next'

const currentScene = useSessionStorage<string>('currentScene', '')
const manualShowVisitMode = ref<boolean>(true)
const showReadMe = ref<boolean>(false)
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
