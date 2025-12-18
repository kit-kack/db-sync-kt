<template>
    <t-layout class="h-screen w-full">
        <t-header
            :class="`flex-center relative  border-b border-solid border-[#e5e5e5] shadow  ${$module === GENERAL_SYNC_MODULE ? '' : 'rounded-b-xl'}`"
        >
            <div class="absolute left-0">
                <t-space align="center">
                    <t-popup destroy-on-close trigger="click">
                        <t-button variant="text">
                            {{ $scene.name }}
                            <template #suffix>
                                <chevron-down-icon
                                    :fill-color="'transparent'"
                                    :stroke-color="'currentColor'"
                                    :stroke-width="2"
                            /></template>
                        </t-button>
                        <template #content>
                            <scene-select />
                        </template>
                    </t-popup>
                    <t-dropdown
                        :options="moduleOptions"
                        :max-column-width="120"
                        :max-height="200"
                        @click="switchModule"
                        trigger="click"
                        v-if="Object.keys(moduleMap).length > 0"
                    >
                        <t-tag>{{ moduleMap[$module]?.name }}</t-tag>
                    </t-dropdown>
                    <slot name="left-switch"></slot>
                </t-space>
            </div>

            <t-space align="center" class="absolute right-5">
                <slot name="right-action"></slot>
                <t-tooltip content="个性化" v-if="$isAdminMode">
                    <t-button
                        theme="default"
                        variant="text"
                        shape="circle"
                        @click="openSceneDetails"
                    >
                        <template #icon>
                            <app-icon
                                :fill-color="'transparent'"
                                :stroke-color="'currentColor'"
                                :stroke-width="2"
                            /> </template
                    ></t-button>
                </t-tooltip>
            </t-space>
            <t-space align="center" class="rounded-sm px-1 py-0.5">
                <slot name="center-status"></slot>
                <template #separator>
                    <t-divider layout="vertical" />
                </template>
            </t-space>
        </t-header>
        <t-content class="p-x-1 h-[calc(100%-var(--td-comp-size-xxxl))]">
            <slot name="default" />
        </t-content>

        <div class="fixed bottom-10 left-[50%] translate-x-[-50%]" v-if="$slots['float-action']">
            <t-space align="center" class="magic-btn-group">
                <slot name="float-action"></slot>
            </t-space>
        </div>

        <div
            class="fixed bottom-2.5 right-2.5 inline-block z-9999!"
            v-if="$slots['corner-action'] || ($isAdminMode && manualShowVisitMode)"
        >
            <t-space align="center">
                <slot name="corner-action"></slot>
                <t-tooltip
                    content="代码实现"
                    v-if="$isAdminMode && lookupList !== undefined && lookupList !== null"
                >
                    <ModuleCodeButton :lookupList="lookupList" />
                </t-tooltip>
                <t-tag
                    theme="warning"
                    size="large"
                    variant="light"
                    closable
                    v-if="$isAdminMode && manualShowVisitMode"
                    @close="manualShowVisitMode = false"
                    >管理员模式
                </t-tag>
            </t-space>
        </div>
    </t-layout>
</template>
<script setup lang="ts">
import { $module, $scene } from '@/store/scene'
import { computed, ref, toRaw } from 'vue'
import { AppIcon, ChevronDownIcon } from 'tdesign-icons-vue-next'
import SceneSelect from '@/modules/components/SceneSelect.vue'
import { $isAdminMode } from '@/store/visit.ts'
import { useTitle } from '@vueuse/core'
import { GENERAL_SYNC_MODULE, type LookupConfig } from '@/modules/type.ts'
import ModuleCodeButton from './components/ModuleCodeButton.vue'
import { showSceneDetailModal } from './utils/showSceneDetailModal'

defineProps<{
    lookupList?: LookupConfig[]
}>()

// ======================= 场景自定义配置操作 =======================

function openSceneDetails() {
    showSceneDetailModal(toRaw($scene.value))
}

// ======================= 当前模块 =====================
const moduleMap = computed(() => {
    return ($scene.value.moduleList || []).reduce((acc, cur) => {
        acc[cur.domain] = cur
        return acc
    }, {})
})
const moduleOptions = computed(() => {
    return ($scene.value.moduleList || []).map((m) => ({
        content: m.name,
        value: m.domain,
        ...m,
    }))
})

function switchModule(module: { domain: string }) {
    $module.value = module.domain
}

// ======================= 标题 =======================
useTitle(`【${$scene.value.name}】数据库同步工具`)

// ======================= 管理员模式 =======================
const manualShowVisitMode = ref<boolean>(true)

// onMounted(() => {
//     openSceneDetails()
// })
</script>

<style scoped lang="scss">
.magic-btn-group {
    height: calc(100% - 10px);
    transition: all 0.2s ease-in-out;
    border-radius: 24px;
    padding: 4px;
    margin: 5px;
    background-color: #fff;
    box-shadow:
        rgba(50, 50, 105, 0.15) 0 2px 5px 0,
        rgba(0, 0, 0, 0.05) 0 1px 1px 0;

    &:hover {
        box-shadow:
            -2px -2px 15px -5px rgba(84, 198, 227, 0.56),
            2px 2px 15px -5px rgba(200, 85, 238, 0.56);
    }
}
</style>
