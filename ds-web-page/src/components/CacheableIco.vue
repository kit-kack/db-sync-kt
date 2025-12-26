<template>
    <img v-if="loaded && !error" :width="size" :src="resolvedSvgUrl" @error="error = true" alt="" />
    <slot v-else name="default" />
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useCacheableIco } from '@/hooks/useCacheableIco.ts'

const props = withDefaults(
    defineProps<{
        url?: string
        size?: string
    }>(),
    {
        size: '16',
    },
)
const { resolvedSvgUrl, loaded } = props.url
    ? useCacheableIco(props.url)
    : { resolvedSvgUrl: '', loaded: false }
const error = ref(false)
</script>

<style scoped lang="scss"></style>
