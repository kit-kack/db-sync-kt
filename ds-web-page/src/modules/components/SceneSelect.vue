<template>
    <t-loading v-if="loading" />
    <div :class="home ? 'home' : 'default'" v-else>
        <t-menu theme="light" :width="home ? 'max(30vw,400px)' : void 0" class="scene-menu">
            <template #logo v-if="home">
                <h3 class="scene-menu-header">数据库同步场景</h3>
            </template>
            <template #operations v-if="home && $isAdminMode">
                <span class="text-[#aaa]">tips: 右键触发删除操作</span>
            </template>

            <template v-for="group in allSceneGroupList" :key="group.name + group.type">
                <template v-if="group.type === 'add'">
                    <t-menu-item
                        :value="SYNC_ADD_ID"
                        :disabled="!home && $currentScene === SYNC_ADD_ID"
                        @click="showSceneDetailModal()"
                    >
                        <template #icon>
                            <add-icon
                                :fill-color="'transparent'"
                                :stroke-color="'currentColor'"
                                :stroke-width="2"
                            />
                        </template>
                        新增场景
                    </t-menu-item>
                </template>
                <template v-else-if="group.type == 'unknown'">
                    <t-dropdown
                        v-for="scene in group.scenes"
                        :key="scene.id"
                        :options="sceneActionList"
                        placement="right"
                        trigger="context-menu"
                        @click="doSceneAction($event, scene)"
                    >
                        <t-menu-item
                            :value="scene.id"
                            :key="scene.id"
                            :disabled="!home && $currentScene === scene.id"
                            @click="clickToSelectScene(scene)"
                        >
                            {{ scene.name }}
                            <t-tag
                                :theme="onScenePolicy(scene, 'primary', 'success', 'warning')"
                                size="small"
                                variant="light"
                                v-if="$isAdminMode"
                            >
                                {{ onScenePolicy(scene, '公开访问', '草稿', '受邀访问') }}
                            </t-tag>
                        </t-menu-item>
                    </t-dropdown>
                </template>
                <template v-else-if="group.scenes">
                    <t-submenu :title="group.name" :value="'group:' + group.name">
                        <t-dropdown
                            v-for="scene in group.scenes"
                            :key="scene.id"
                            :options="sceneActionList"
                            placement="right"
                            trigger="context-menu"
                            @click="doSceneAction($event, scene)"
                        >
                            <t-menu-item
                                :value="scene.id"
                                :key="scene.id"
                                :disabled="!home && $currentScene === scene.id"
                                @click="clickToSelectScene(scene)"
                            >
                                {{ scene.name }}
                                <t-tag
                                    :theme="onScenePolicy(scene, 'primary', 'success', 'warning')"
                                    size="small"
                                    variant="light"
                                    v-if="$isAdminMode"
                                >
                                    {{ onScenePolicy(scene, '公开访问', '草稿', '受邀访问') }}
                                </t-tag>
                            </t-menu-item>
                        </t-dropdown>
                    </t-submenu>
                </template>
            </template>
        </t-menu>
    </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, toValue } from 'vue'
import { $currentScene, reloadScene, type SceneGroup, type SceneInstance } from '@/store/scene'
import { $axios } from '@/utils/init-axios'
import { $isAdminMode } from '@/store/visit.ts'
import { AddIcon } from 'tdesign-icons-vue-next'
import { DialogPlugin, type DropdownOption } from 'tdesign-vue-next'
import { showSceneDetailModal } from '../utils/showSceneDetailModal'

const props = defineProps<{
    home?: boolean
}>()
const loading = ref(true)
const SYNC_ADD_ID = 'db-sync-add'

// ======================= 场景管理 =======================
const remoteSceneGroupList = ref<SceneGroup[]>([])
const allSceneGroupList = computed<SceneGroup[]>(() => {
    const all: SceneGroup[] = []
    all.push(...remoteSceneGroupList.value)

    if ($isAdminMode.value) {
        all.push({
            name: '新增场景',
            type: 'add',
        })
    }

    console.log('all', all)

    return all
})

// 请求远程场景列表
function requestRemoteSceneList(immediate?: boolean) {
    loading.value = true
    $axios.get('/api/scene/all').then((res) => {
        const list = res.data as SceneInstance[]

        const sceneGroupMap = list.reduce(
            (acc, scene) => {
                const key = scene.groupName || '未命名分组'
                const group = acc[key] || {
                    name: key,
                    scenes: [],
                    type: scene.groupName == null ? 'unknown' : void 0,
                }
                group.scenes!.push(scene)
                acc[key] = group
                return acc
            },
            {} as Record<string, SceneGroup>,
        )
        remoteSceneGroupList.value = Object.values(sceneGroupMap)
        const confPrefixList = list.map((scene) => `db[${scene.id}]:`)

        const toDeleteLocalKey: string[] = []
        for (let i = 0; i < localStorage.length; i++) {
            const key = localStorage.key(i)
            if (key == null || !key.startsWith('db[')) {
                continue
            }
            if (!confPrefixList.some((prefix) => key.startsWith(prefix))) {
                toDeleteLocalKey.push(key)
            }
        }

        // 删除本地无用配置
        toDeleteLocalKey.forEach((key) => {
            localStorage.removeItem(key)
        })

        if ((props.home && toValue($currentScene)) || immediate) {
            // 直接跳转
            const scene = list.find((s) => s.id === toValue($currentScene))
            if (scene) {
                clickToSelectScene(scene)
            } else {
                $currentScene.value = ''
            }
        }
        loading.value = false
    })
}
onMounted(() => {
    requestRemoteSceneList()
})

function clickToSelectScene(scene: SceneInstance) {
    $axios.get(`/api/scene/detail/${scene.id}`).then((res) => {
        reloadScene(res.data)
    })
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

const sceneActionList: DropdownOption[] = [
    {
        content: '删除',
        value: 'delete',
        theme: 'error',
    },
]

function doSceneAction(item: DropdownOption, scene: SceneInstance) {
    if (item.value === 'delete') {
        deleteScene(scene)
    }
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
