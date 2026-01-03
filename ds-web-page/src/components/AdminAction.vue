<template>
    <div class="relative">
        <slot name="default"></slot>
        <RiShieldCheckFill size="10" class="absolute right-1 bottom-0.5" color="#fdcb6e" />
    </div>
</template>

<script lang="ts" setup>
import { RiShieldCheckFill } from '@remixicon/vue'
</script>

<style></style>
