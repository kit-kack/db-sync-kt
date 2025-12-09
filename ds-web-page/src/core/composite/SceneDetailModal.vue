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
                </div>
            </template>
        </t-image>
    </t-form>
</template>

<script setup lang="ts">
import { type SceneDetails } from '@/store/scene'
import pureImgUrl from '@/asserts/presets/pure.png?url'
import { $axios, APP_URL } from '@/utils/init-axios'
import { computed, onMounted, ref, toValue } from 'vue'
import { useCopyAction } from '@/hooks/useCopyAction.ts'
import type { ModuleRootTemplate } from '@/modules/type'

const props = defineProps<{
    detail: SceneDetails
}>()

const inviteUrl = computed(() => `${APP_URL}/invite/${props.detail.id}`)

const { copy, errorContent } = useCopyAction()

function copyAuthLink() {
    copy(toValue(inviteUrl))
}

// ================================ 模块列表 ================================
const moduleTemplateList = ref<ModuleRootTemplate[]>([])

onMounted(() => {
    console.log('onMounted')
    $axios.get('/api/template/all').then((res) => {
        moduleTemplateList.value = res.data as ModuleRootTemplate[]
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
