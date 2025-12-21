<template>
    <t-form class="w-full h-[50vh]" size="small" label-align="left">
        <div class="scene-detail-bottom">
            <t-input-group>
                <t-auto-complete
                    :options="sceneFormInfo.groupList"
                    placeholder="未命名分组"
                    class="reset-input scene-group-input"
                    v-model="detail.groupName"
                />
                <t-input
                    class="scene-name-input reset-input"
                    placeholder="请输入场景名称"
                    v-model="detail.name"
                    autofocus
                >
                </t-input>
            </t-input-group>

            <t-form-item label="访问权限">
                <t-radio-group v-model="detail.policy">
                    <t-radio value="draft">草稿</t-radio>
                    <t-radio value="public">公开访问</t-radio>
                    <t-radio value="auth"
                        >受邀访问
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
            </t-form-item>

            <t-divider />

            <div class="scene-module-list">
                <t-list class="max-h-[200px]! bg-transparent!" size="small">
                    <t-list-item
                        v-for="mt in sceneFormInfo.templateList"
                        :key="mt.domain"
                        :class="`module-template-item ${mt.enabled ? 'enabled' : 'disabled'}`"
                        @click="toggleModuleSelect($event, mt)"
                    >
                        <t-list-item-meta>
                            <template #title
                                >{{ mt.name }}
                                <t-tag
                                    v-if="mt.name === '字典生成'"
                                    theme="warning"
                                    size="small"
                                    variant="light"
                                    >beta</t-tag
                                ></template
                            >
                            <template #description>{{ mt.desc }}</template>
                        </t-list-item-meta>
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
                                        !mt.enabled ||
                                        (isEdit && mt.domain === ALL_GROUPS.GENERAL_SYNC.group)
                                    "
                                />
                                <t-checkbox
                                    v-model="mt.enabled"
                                    size="small"
                                    :disabled="mt.domain === ALL_GROUPS.GENERAL_SYNC.group"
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
import { MessagePlugin } from 'tdesign-vue-next'
import { useGetSceneFormInfo } from '../hooks/useGetSceneFormInfo'
import { type ModalConfirmOptionsOrProps } from '@/utils/showModal'
import { ALL_GROUPS } from '../all-groups'
import type { ModuleRootTemplate } from '../type'

const props = defineProps<
    ModalConfirmOptionsOrProps<void> & {
        instance?: SceneInstance
    }
>()

const detail = ref<Partial<SceneInstance>>({
    ...(props.instance || {}),
    policy: props.instance?.policy || 'draft',
})
const isEdit = computed(() => props.instance != null)

const inviteUrl = computed(() => `${APP_URL}/invite/${detail.value.id}`)

const { copy, errorContent } = useCopyAction()

function copyAuthLink() {
    copy(toValue(inviteUrl))
}

// ================================ 模块列表 ================================
const { sceneFormInfo } = useGetSceneFormInfo(props.instance)
function toggleModuleSelect(e: MouseEvent, mt: ModuleRootTemplate) {
    const el = e.target as HTMLElement
    if (
        el.closest('.module-profile-select,.t-checkbox') ||
        mt.domain === ALL_GROUPS.GENERAL_SYNC.group
    ) {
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
            throw new Error('场景名称不能为空')
        }
        const moduleList = sceneFormInfo.value.templateList.filter((mt) => mt.enabled)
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

    .reset-input {
        :deep(.t-input) {
            border-color: transparent;
            background-color: transparent;
        }
        :deep(.t-input--focused) {
            outline: none !important;
            box-shadow: none !important;
        }
    }

    .scene-name-input {
        :deep(.t-input) {
            font-size: 24px;
            margin-bottom: 20px;
        }
    }
    .scene-group-input {
        :deep(.t-input) {
            background-color: #62626230;
            box-shadow: 0 7px 29px 0 rgba(100, 100, 111, 0.2);
            border-radius: 4px;
        }
        width: 115px !important;
    }

    .module-template-item {
        margin: 8px;
        border: 1.5px solid transparent;
        border-radius: 4px;
        background-color: rgba(255, 255, 255, 0.8);
        backdrop-filter: blur(2px);
        transition: all 0.2s;
        box-shadow: 0 2px 8px 0 rgba(99, 99, 99, 0.2);
        &.enabled {
            border-color: #0052d9;
            box-shadow: 0 2px 8px 0 #0052d950;
        }
    }
}
</style>
