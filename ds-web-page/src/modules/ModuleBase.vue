<template>
    <t-layout class="h-screen w-full">
        <t-header
            class="flex-center relative rounded-b-xl border-b border-solid border-[#e5e5e5] shadow"
        >
            <div class="absolute left-0">
                <t-space align="center">
                    <t-popup destroy-on-close>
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
                    >
                        <t-tag>{{ mockModuleObj[$module]?.name || '通用同步数据' }}</t-tag>
                    </t-dropdown>
                    <t-popup destroy-on-close>
                        <div></div>
                        <template #content> xxx </template>
                    </t-popup>
                    <slot name="left-switch"></slot>
                </t-space>
            </div>

            <t-space class="absolute right-5">
                <slot name="right-action"></slot>
                <t-tooltip
                    content="代码实现"
                    v-if="$isAdminMode && moduleList && moduleList.length > 0"
                >
                    <ModuleCodeButton :moduleList="moduleList" />
                </t-tooltip>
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
    </t-layout>
</template>
<script setup lang="ts">
import { $module, $scene, type SceneDetails, type SceneInstance } from '@/store/scene'
import { computed, h, ref, toValue } from 'vue'
import { AppIcon, ChevronDownIcon } from 'tdesign-icons-vue-next'
import { $axios } from '@/utils/init-axios'
import SceneDetailModal from '@/core/composite/SceneDetailModal.vue'
import SceneSelect from '@/core/SceneSelect.vue'
import { $isAdminMode } from '@/store/visit.ts'
import { useTitle } from '@vueuse/core'
import type { ModuleConfig } from '@/modules/type.ts'
import ModuleCodeButton from './components/ModuleCodeButton.vue'
import { DialogPlugin } from 'tdesign-vue-next'

const currentSceneName = computed(() => $scene.value.name)

defineProps<{
    moduleList?: ModuleConfig[]
}>()

// ======================= 场景自定义配置操作 =======================
const sceneDetails = ref<SceneDetails>({
    id: $scene.value.id,
    name: currentSceneName.value,
    bgId: $scene.value.bgId,
    policy: $scene.value.policy || 'draft',
})

function openSceneDetails() {
    sceneDetails.value = {
        ...toValue($scene),
        policy: $scene.value.policy || 'draft',
        visible: true,
    }
    const instance = DialogPlugin.confirm({
        width: '40vw',
        header: '场景个性化',
        closeBtn: false,
        confirmBtn: '保存',
        onConfirm: () => {
            const obj = {
                name: sceneDetails.value.name,
                bgId: sceneDetails.value.bgId,
                policy: sceneDetails.value.policy || 'draft',
            }
            updateScene(obj).then(() => {
                $scene.value.name = obj.name
                $scene.value.bgId = obj.bgId
                $scene.value.policy = obj.policy
                instance.destroy()
            })
        },
        body: () => h(SceneDetailModal, { detail: sceneDetails.value }),
    })
}

function updateScene(scene: Partial<SceneInstance>) {
    return $axios.post('/api/scene', {
        ...scene,
        id: $scene.value.id,
    })
}

// ======================= 当前模块 =====================
const mockModuleObj = {
    general: {
        name: '通用同步数据',
    },
    test: {
        name: '测试模块',
    },
}
const moduleOptions = computed(() => {
    return Object.keys(mockModuleObj).map((key) => ({
        content: mockModuleObj[key].name,
        value: key,
    }))
})

function switchModule(module: any) {
    $module.value = module.value
}

// ======================= 标题 =======================
useTitle(`【${$scene.value.name}】数据库同步工具`)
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
