<template>
    <t-form>
        <t-image
            class="scene-image-container"
            :src="realBgUrl"
            fit="cover"
            :style="{ width: '100%', height: '40vh' }"
        >
            <template #overlay-content>
                <div class="scene-detail-top">
                    <t-space class="scene-image-upload">
                        <t-tag theme="primary" variant="light" @click="open"> 上传 </t-tag>
                        <t-tag v-if="detail.bgId" theme="warning" variant="light" @click="reset">
                            重置
                        </t-tag>
                    </t-space>
                </div>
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
                            {{errorCopy ? inviteUrl: '复制链接'}}
                          </t-link>

                        </t-radio
                        >
                    </t-radio-group>
                </div>
            </template>
        </t-image>
    </t-form>
</template>

<script setup lang="ts">
import { type SceneDetails } from '@/store/scene'
import pureImgUrl from '@/asserts/presets/pure.png?url'
import { useFileDialog } from '@vueuse/core'
import { $axios, APP_URL } from '@/utils/init-axios'
import {computed, ref, toValue} from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'

const props = defineProps<{
    detail: SceneDetails
}>()

const { open, onChange } = useFileDialog({
    accept: 'image/*',
    multiple: false,
    reset: true,
})
const inviteUrl = computed(()=> `${APP_URL}/invite/${props.detail.id}`)
const errorCopy = ref<boolean>()

const realBgUrl = computed(() => {
    if (props.detail.bgId) {
        // 使用服务器url
        return `${APP_URL}/api/resource/preview/${props.detail.bgId}`
    }
    // 没有使用默认图片
    return pureImgUrl
})

onChange((files) => {
    if (files == null || files.length < 1) return
    const file = files[0]
    // 上传到服务器
    const formData = new FormData()
    formData.append('file', file!)
    formData.append('remark', 'scene-bg')
    $axios
        .post('/api/resource/upload', formData)
        .then((res) => {
            if (res.status !== 200) {
                MessagePlugin.error(`[${res.status}] ${res.statusText}`)
                return
            }
            console.log('upload result', res)
            // 上传成功后，更新bgUrl
            // eslint-disable-next-line vue/no-mutating-props
            props.detail.bgId = res.data as string
        })
        .catch((err) => {
            console.log(err)
            MessagePlugin.error('文件过大上传失败')
        })
})

function reset() {
    // eslint-disable-next-line vue/no-mutating-props
    props.detail.bgId = ''
}

function copyAuthLink() {
  const inviteUrlValue = toValue(inviteUrl)
  if(navigator.clipboard){
    navigator.clipboard.writeText(inviteUrlValue).then(() => {
      MessagePlugin.success('已复制')
    })
    return;
  }
  if(document.execCommand('copy', true, inviteUrlValue)){
    MessagePlugin.success('已复制')
    return;
  }
  errorCopy.value = true
  MessagePlugin.error('复制失败，请手动复制')

}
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
