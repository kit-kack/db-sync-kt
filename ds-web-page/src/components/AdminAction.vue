<template>
    <div class="relative">
        <slot name="default"></slot>
        <RiShieldCheckFill size="10" class="absolute right-[4px] bottom-[2px]" color="#fdcb6e" />
    </div>
</template>

<script lang="ts" setup>
import { RiShieldCheckFill } from '@remixicon/vue'
</script>

<style></style>
