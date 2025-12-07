<template>
    <template v-if="$module === 'general'">
        <GeneralSync />
    </template>
    <template v-else>
        <DictTableModule />
    </template>
</template>
<script setup lang="ts">
import { $module } from '@/store/scene'
import GeneralSync from '@/core/GeneralSync.vue'
import DictTableModule from '@/dict/DictTableModule.vue'
</script>
