<template>
    <template v-if="true">
        <DictTableModule />
    </template>
    <template v-else>
        <GeneralSync />
    </template>
</template>
<script setup lang="ts">
import { $module } from '@/store/scene'
import TestModule from './TestModule.vue'
import GeneralSync from '@/core/GeneralSync.vue'
import DictTableModule from '@/dict/DictTableModule.vue'
import { ref } from 'vue'
</script>
