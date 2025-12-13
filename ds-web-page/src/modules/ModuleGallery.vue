<template>
    <CurrentModule />
</template>
<script setup lang="ts">
import { $module } from '@/store/scene'
import { computed, defineAsyncComponent } from 'vue'
import { TEMPLATE_MAPPING } from './type'
import InvalidModule from './InvalidModule.vue'

const CurrentModule = computed(() => {
    const loader = TEMPLATE_MAPPING[$module.value]
    if (loader) {
        return defineAsyncComponent(loader)
    }
    return InvalidModule
})
</script>
