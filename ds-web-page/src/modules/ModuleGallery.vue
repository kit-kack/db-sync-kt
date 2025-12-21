<template>
    <CurrentModule />
</template>
<script setup lang="ts">
import { $module } from '@/store/scene'
import { computed, defineAsyncComponent } from 'vue'
import InvalidModule from './InvalidModule.vue'
import { ALL_GROUPS } from './all-groups'
import type { LookupGroup } from './type'

const CurrentModule = computed(() => {
    const loader = (ALL_GROUPS[$module.value] as LookupGroup<any> | undefined)?.component
    if (loader) {
        return defineAsyncComponent(loader)
    }
    return InvalidModule
})
</script>
