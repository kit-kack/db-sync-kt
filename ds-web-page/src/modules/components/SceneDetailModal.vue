<template>
    <t-form>
        <t-image
            class="scene-image-container"
            :src="pureImgUrl"
            fit="cover"
            :style="{ width: '100%', height: '40vh' }"
        >
            <template #overlay-content>
                <div class="scene-detail-bottom">
                    <t-input placeholder="请输入场景名称" v-model="detail.name" />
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

                    <t-divider title="模块列表" />

                    <div class="scene-detail-form">
                        <t-list :split="true">
                            <t-list-item
                                v-for="mt in moduleTemplateList"
                                :key="mt.key"
                                class="mb-2.5"
                            >
                                {{ mt.desc }}
                                <template #action>
                                    <t-checkbox v-model="mt.enabled" />
                                </template>
                            </t-list-item>
                        </t-list>
                    </div>
                </div>
            </template>
        </t-image>
    </t-form>
</template>

<script setup lang="ts">
import { $scene, type SceneInstance } from '@/store/scene'
import pureImgUrl from '@/asserts/presets/pure.png?url'
import { $axios, APP_URL } from '@/utils/init-axios'
import { computed, onMounted, ref, toValue } from 'vue'
import { useCopyAction } from '@/hooks/useCopyAction.ts'
import { useGetModuleTemplateList } from '../hooks/useGetModuleTemplateList'

const props = defineProps<{
    onConfirm: (callback: () => Promise<void>) => void
}>()

const detail = ref<SceneInstance>({
    ...toValue($scene),
    policy: $scene.value.policy || 'draft',
})

const inviteUrl = computed(() => `${APP_URL}/invite/${detail.value.id}`)

const { copy, errorContent } = useCopyAction()

function copyAuthLink() {
    copy(toValue(inviteUrl))
}

// ================================ 模块列表 ================================
const { moduleTemplateList } = useGetModuleTemplateList()

// ================================ 保存操作 ================================
onMounted(() => {
    props.onConfirm(async () => {
        const moduleList = moduleTemplateList.value.filter((mt) => mt.enabled)
        const obj = {
            ...detail.value,
            id: $scene.value.id,
            moduleList,
        }

        await $axios.post('/api/scene', obj)
    })
})
</script>

<style scoped lang="scss">
.scene-image-container {
    .scene-detail-top {
        height: calc(100% - 100px);
        position: relative;
        .scene-image-upload {
            opacity: 0;
            position: absolute;
            right: 50%;
            top: 50%;
            transform: translate(50%, -50%);
            border-radius: 4px;
            transition: opacity 0.3s;
        }

        &:hover {
            .scene-image-upload {
                opacity: 1;
            }
        }
    }
    .scene-detail-bottom {
        height: 100px;
        width: 100%;
        background-color: rgba(255, 255, 255, 0.4);
        backdrop-filter: blur(2px);
        padding: 10px 20px;
        :deep(.t-input) {
            border-color: transparent;
            background-color: transparent;
            margin-bottom: 20px;
            font-size: 20px;
        }
        :deep(.t-input--focused) {
            outline: none !important;
            box-shadow: none !important;
        }
    }
}
.scene-detail-form {
    width: 100%;
    background-color: rgba(255, 255, 255, 0.8);
    backdrop-filter: blur(2px);
    padding: 10px 20px;
}
</style>
