import { computed, ref } from 'vue'

export const $visitMode = ref<string>('')

export const $isAdminMode = computed(() => $visitMode.value === 'admin')
