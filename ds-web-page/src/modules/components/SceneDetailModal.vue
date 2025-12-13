<template>
    <t-form class="w-full h-[50vh]">
        <div class="scene-detail-bottom">
            <t-input
                class="scene-name-input"
                placeholder="请输入场景名称"
                v-model="detail.name"
                autofocus
            />
            <t-radio-group v-model="detail.policy">
                <t-radio value="draft">草稿</t-radio>
                <t-radio value="public">公开访问</t-radio>
                <t-radio value="auth"
                    >权限访问
                    <t-link
                        theme="primary"
                        size="small"
                        @click="copyAuthLink"
                        v-if="detail.policy === 'auth'"
                    >
                        {{ errorContent ? errorContent : '复制链接' }}
                    </t-link>
                </t-radio>
            </t-radio-group>

            <t-divider>模块列表</t-divider>

            <div class="scene-module-list">
                <t-list class="max-h-[200px]! bg-transparent!" size="small">
                    <t-list-item
                        v-for="mt in moduleTemplateList"
                        :key="mt.domain"
                        :class="`module-template-item ${mt.enabled ? 'enabled' : 'disabled'}`"
                        @click="toggleModuleSelect($event, mt)"
                    >
                        <t-list-item-meta :title="mt.name" :description="mt.desc" />
                        <template #action>
                            <t-space align="center">
                                <t-select
                                    v-model="mt.profile"
                                    :options="
                                        (mt.logicProfileList || []).map((item) => ({
                                            label: item,
                                            value: item,
                                        }))
                                    "
                                    size="small"
                                    class="w-[120px]! module-profile-select"
                                    :disabled="
                                        !mt.enabled || (isEdit && mt.domain === GENERAL_SYNC_MODULE)
                                    "
                                />
                                <t-checkbox
                                    v-model="mt.enabled"
                                    size="small"
                                    :disabled="mt.domain === GENERAL_SYNC_MODULE"
                                />
                            </t-space>
                        </template>
                    </t-list-item>
                </t-list>
            </div>
        </div>
    </t-form>
</template>

<script setup lang="ts">
import { reloadScene, type SceneInstance } from '@/store/scene'
import { $axios, APP_URL } from '@/utils/init-axios'
import { computed, onMounted, ref, toValue } from 'vue'
import { useCopyAction } from '@/hooks/useCopyAction.ts'
import { useGetModuleTemplateList } from '../hooks/useGetModuleTemplateList'
import { GENERAL_SYNC_MODULE, type ModuleRootTemplate } from '../type'
import { MessagePlugin } from 'tdesign-vue-next'

const props = defineProps<{
    onConfirm: (callback: () => Promise<void>) => void
    instance?: SceneInstance
}>()

const detail = ref<Partial<SceneInstance>>({
    ...(props.instance || {}),
    policy: props.instance?.policy || 'draft',
})
const isEdit = computed(() => !!props.instance)

const inviteUrl = computed(() => `${APP_URL}/invite/${detail.value.id}`)

const { copy, errorContent } = useCopyAction()

function copyAuthLink() {
    copy(toValue(inviteUrl))
}

// ================================ 模块列表 ================================
const { moduleTemplateList } = useGetModuleTemplateList(props.instance)
function toggleModuleSelect(e: MouseEvent, mt: ModuleRootTemplate) {
    const el = e.target as HTMLElement
    if (el.closest('.module-profile-select,.t-checkbox') || mt.domain === GENERAL_SYNC_MODULE) {
        return
    }
    mt.enabled = !mt.enabled
}

// ================================ 保存操作 ================================
onMounted(() => {
    props.onConfirm(async () => {
        // 校验名称
        if (!detail.value.name) {
            MessagePlugin.warning('场景名称不能为空')
        }
        const moduleList = moduleTemplateList.value.filter((mt) => mt.enabled)
        const obj = {
            ...detail.value,
            configuration: null,
            moduleList,
        }

        const res = await $axios.post('/api/scene', obj)
        reloadScene(res.data)
    })
})
</script>

<style scoped lang="scss">
.scene-detail-bottom {
    height: 100px;
    width: 100%;
    background-color: rgba(255, 255, 255, 0.4);
    backdrop-filter: blur(2px);
    padding: 10px 20px;
    .scene-name-input {
        :deep(.t-input) {
            border-color: transparent;
            background-color: transparent;
            margin-bottom: 20px;
            font-size: 24px;
        }
        :deep(.t-input--focused) {
            outline: none !important;
            box-shadow: none !important;
        }
    }

    .module-template-item {
        margin-bottom: 5px;
        border: 1.5px solid #dfe1e6;
        border-radius: 4px;
        background-color: rgba(255, 255, 255, 0.8);
        backdrop-filter: blur(2px);
        transition: all 0.2s;
        &.enabled {
            border-color: #409eff;
        }
    }
}
</style>
