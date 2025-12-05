<template>
    <t-loading v-if="loading" />
    <div :class="home ? 'home' : 'default'" v-else>
        <t-menu theme="light" :width="home ? '30vw' : void 0" class="scene-menu">
            <template #logo v-if="home">
                <h3 class="scene-menu-header">数据库同步场景</h3>
            </template>
            <t-menu-item
                v-for="scene in allSceneList"
                :value="scene.id"
                :key="scene.id"
                :disabled="!home && currentScene === scene.id"
                @click="clickToSelectScene(scene)"
            >
                <template #icon v-if="scene.id === SYNC_ADD_ID">
                    <add-icon
                        :fill-color="'transparent'"
                        :stroke-color="'currentColor'"
                        :stroke-width="2"
                    />
                </template>
                {{ scene.name }}
                <template v-if="scene.id !== SYNC_ADD_ID">
                    <t-tag
                        :theme="onScenePolicy(scene, 'primary', 'success', 'warning')"
                        size="small"
                        variant="light"
                        :closable="$isAdminMode"
                        @close="deleteScene(scene)"
                    >
                        {{ onScenePolicy(scene, '公开访问', '草稿', '权限访问') }}
                    </t-tag>
                </template>
            </t-menu-item>
        </t-menu>
    </div>
</template>

<script setup lang="ts">
import { useSessionStorage } from '@vueuse/core'
import { computed, onMounted, ref, toValue } from 'vue'
import { $module, $scene, type SceneInstance, useLocalSceneList } from '@/store/scene'
import { $axios } from '@/utils/init-axios'
import { $isAdminMode } from '@/store/visit.ts'
import { AddIcon } from 'tdesign-icons-vue-next'
import { DialogPlugin } from 'tdesign-vue-next'

const props = defineProps<{
    home?: boolean
}>()
const loading = ref(true)
const SYNC_ADD_ID = 'db-sync-add'

const currentScene = useSessionStorage<string>('currentScene', '')

// ======================= 场景管理 =======================
const remoteSceneList = ref<SceneInstance[]>([])
const localSceneList = useLocalSceneList()
const allSceneList = computed<SceneInstance[]>(() => {
    const all: SceneInstance[] = []
    const map: Record<string, SceneInstance> = {}

    remoteSceneList.value.forEach((scene) => {
        map[scene.name] = scene
        all.push(scene)
    })

    localSceneList.value.forEach((scene) => {
        const existInstance = map[scene.name]
        if (existInstance) {
            existInstance.local = scene
        }
    })

    if ($isAdminMode.value) {
        all.push({
            id: SYNC_ADD_ID,
            name: '新增场景',
            configuration: '',
            runningSessionKey: {},
            status: null,
        })
    }

    return all
})

// 请求远程场景列表
function requestRemoteSceneList(immediate?: boolean) {
    loading.value = true
    $axios.get('/api/scene/all').then((res) => {
        remoteSceneList.value = res.data

        if ((props.home && currentScene) || immediate) {
            // 直接跳转
            const scene = remoteSceneList.value.find((s) => s.id === currentScene.value)
            if (scene) {
                clickToSelectScene(scene)
            } else {
                currentScene.value = ''
            }
        }
        loading.value = false
    })
}
onMounted(() => {
    requestRemoteSceneList()
})

function clickToSelectScene(scene: SceneInstance) {
    if (scene.id === SYNC_ADD_ID) {
        $axios.get('/api/scene/init').then((res) => {
            const newScene = res.data as SceneInstance
            currentScene.value = newScene.id
            $scene.value = { ...newScene, status: null, runningSessionKey: {} }
        })
    } else {
        currentScene.value = scene.id
        $scene.value = { ...toValue(scene), status: null, runningSessionKey: {} }
    }
    // 重置为默认
    $module.value = ''
}

function onScenePolicy(
    scene: SceneInstance,
    publicPolicyContent: string,
    draftPolicyContent: string,
    authPolicyContent: string,
) {
    if (scene.policy === 'public') {
        return publicPolicyContent
    }
    if (scene.policy === 'draft' || !scene.policy) {
        return draftPolicyContent
    }
    return authPolicyContent
}

function deleteScene(scene: SceneInstance) {
    const instance = DialogPlugin.confirm({
        theme: 'warning',
        header: '警示',
        body: `是否删除[${scene.name}]场景?`,
        onConfirm: async () => {
            await $axios.delete(`/api/scene/${scene.id}`)
            localStorage.removeItem(`local-conf-${scene.id}`)
            // 再次去请求
            instance.destroy()
            requestRemoteSceneList(true)
        },
    })
}
</script>

<style scoped lang="scss">
.home {
    .scene-menu {
        box-shadow: rgba(0, 0, 0, 0.16) 0 1px 4px;
        border-radius: 4px;
    }
    .scene-menu-header {
        text-align: center;
        width: 100%;
        margin-left: 0 !important;
    }
}
.scene-menu {
    min-width: 300px;
}
</style>
