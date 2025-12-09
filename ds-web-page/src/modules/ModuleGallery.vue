<template>
    <template v-if="$module === 'test'">
      <DictTableModule />
    </template>
    <template v-else>
      <GeneralSync />
    </template>
</template>
<script setup lang="ts">
import {$module} from '@/store/scene'
import GeneralSync from '@/core/GeneralSync.vue'
import DictTableModule from '@/dict/DictTableModule.vue'
</script>
