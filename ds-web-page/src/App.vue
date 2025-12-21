<template>
    <main
        class="flex items-center justify-center relative overflow-hidden h-screen mx-auto lg:w-[calc(1200/1700*100%)] w-full"
    >
        <template v-if="$currentScene && $scene.id !== ''">
            <modules-gallery :key="$currentScene" />
            <!-- <modules-gallery :current-scene-name="currentScene" :key="currentScene" /> -->
            <!-- <scene :current-scene-name="currentScene" :key="currentScene" /> -->
        </template>
        <template v-else>
            <div class="flex items-center justify-center h-full">
                <scene-select home />
            </div>
        </template>
        <t-space class="fixed left-2 bottom-2" v-if="showBtn">
            <t-button variant="text" shape="circle" @click="showConfigModal">
                <template #icon>
                    <RiSignalTowerLine size="16" />
                </template>
            </t-button>
        </t-space>
    </main>
</template>

<script setup lang="ts">
import { $currentScene, $scene } from '@/store/scene'
import SceneSelect from '@/modules/components/SceneSelect.vue'
import ModulesGallery from '@/modules/ModuleGallery.vue'
import { RiSignalTowerLine } from '@remixicon/vue'
import { showModal } from './utils/showModal'
import IsolateConfig from './components/IsolateConfig.vue'
import { h } from 'vue'

const showBtn = import.meta.env.MODE === 'isolate' || import.meta.env.MODE === 'utools'

function showConfigModal() {
    showModal<void>((options) => ({
        header: '配置',
        body: () => h(IsolateConfig, { ...options }),
    })).then(() => {
        location.reload()
    })
}
</script>
