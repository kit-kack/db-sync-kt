<template>
    <main id="outline-container">
        <template v-if="$currentScene && $scene.id !== ''">
            <modules-gallery :key="$currentScene" />
            <!-- <modules-gallery :current-scene-name="currentScene" :key="currentScene" /> -->
            <!-- <scene :current-scene-name="currentScene" :key="currentScene" /> -->
        </template>
        <template v-else>
            <t-space size="large" align="center">
                <scene-select home />
            </t-space>
        </template>
    </main>
</template>

<script setup lang="ts">
import { $currentScene, $scene } from '@/store/scene'
import SceneSelect from '@/modules/components/SceneSelect.vue'
import ModulesGallery from '@/modules/ModuleGallery.vue'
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
