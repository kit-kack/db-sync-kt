<template>
    <textarea
        id="editor"
        :value="configuration"
        @input="configuration = ($event.target as HTMLTextAreaElement).value"
    ></textarea>
</template>

<script setup lang="ts">
const configuration = defineModel<string>('configuration')
</script>

<style scoped></style>
