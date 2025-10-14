<template>
  <t-layout>
    <t-aside style="height: 100vh">
      <t-menu
        theme="light"
        :value="currentScene"
        style="margin-right: 50px; border-right: 1px solid #eee"
      >
        <template #logo>
          <h2 style="font-weight: bold">数据库同步工具123</h2>
        </template>
        <t-menu-item
          v-for="(scene, index) in allSceneList"
          :value="scene.name"
          :key="scene.name + '_' + index + '_' + sessionTime"
          @click="currentScene = scene.name"
        >
          <template #icon>
            <!-- <t-icon name="browse" v-if="currentScene === scene.name" /> -->
            <t-icon name="cloud" v-if="scene.remote" />
            <t-icon name="api" v-else />
          </template>
          <template v-if="operateIndex === index">
            <t-input v-model="scene.name" />
          </template>
          <template v-else>
            {{ scene.name }}
            <t-tag
              theme="success"
              variant="light"
              shape="round"
              v-if="!!runningSessionMap[scene.name]"
            >运行中</t-tag
            >
          </template>
        </t-menu-item>
        <t-menu-item
          value="db-sync-scene-add"
          :disabled="true"
          @click="addScene"
        >
          <template #icon>
            <t-icon name="add" />
          </template>
          新增场景
        </t-menu-item>
      </t-menu>
    </t-aside>
    <t-layout style="height: 100vh">
      <t-content style="padding-right: 5px">
        <template v-if="currentScene && allSceneList.length > 0">
          <scene
            :currentSceneName="currentScene"
            :key="currentScene + '_' + currentSceneRunningKey.sessionId"
            :currentSceneRunningKey="currentSceneRunningKey"
            @run-trigger="invokeNow"
          />
        </template>
        <template v-else>
          <t-empty title="请选择相应场景"> </t-empty>
        </template>
      </t-content>
    </t-layout>
  </t-layout>
</template>

<script setup lang="ts">
import Scene from "./core/Scene.vue";
import {useTimeInvoker} from "@/hooks/useTimeInvoker";
import {useSessionStorage} from "@vueuse/core";
import {computed, onMounted, provide, reactive, ref, watch} from "vue";
import {
  $scene,
  type RunningSessionInfo,
  type RunningSessionKey,
  type SceneInstance,
  useLocalSceneList
} from "@/store/scene";
import {$axios} from "@/utils/init-axios";

const currentScene = useSessionStorage<string>('currentScene','')
const operateIndex = ref(-1)

// ======================= 场景管理 =======================
const remoteSceneList = ref<SceneInstance[]>([])
const localSceneList = useLocalSceneList()
const allSceneList = computed<SceneInstance[]>(()=>{
  const all: SceneInstance[] = []
  const map: Record<string, SceneInstance> = {}

  remoteSceneList.value.forEach((scene) => {
    scene.remote = true
    map[scene.name] = scene
    all.push(scene)
  })

  localSceneList.value.forEach((scene) => {
    const existInstance = map[scene.name]
    if(existInstance && existInstance.remote){
      existInstance.local = scene
    }else{
      map[scene.name] = scene
      all.push(scene)
    }
  })
  return all
})
watch([()=> currentScene.value, ()=> allSceneList.value], ([newValue, list]) => {
  $scene.value = list.find((scene: SceneInstance) => scene.name === newValue) || {
    name: "",
    configuration: ""
  }
},{
  immediate: true
})

// 请求远程场景列表
function requestRemoteSceneList(){
  $axios.get('/api/scene/all').then(res=>{
    remoteSceneList.value = res.data
  })
}
onMounted(()=>{
  requestRemoteSceneList()
})

/**
 * 新增场景
 */
function addScene(){
  localSceneList.value.push({
    name: "场景" + (localSceneList.value.length + 1),
    configuration: ""
  })
}


// ======================= 会话管理 =======================
const runningSessionMap = ref<Record<string, RunningSessionInfo>>({})

const sessionTime = ref<number>(0)
const currentSceneRunningKey = computed<RunningSessionKey>(()=>{
  const scene = currentScene.value as string
  if(!scene || !runningSessionMap.value[scene]){
    return {}
  }
  const session = runningSessionMap.value[scene]
  return {
    type: sessionStorage.getItem("dbsessionid") === session.sessionId ? 'self' : 'other',
    ...session
  }
})
const {invokeNow} = useTimeInvoker({
  immediate: true,
  interval: 5000,
  callback: async ()=>{
    const res = await $axios.get("/api/running")
    runningSessionMap.value = res.data
    sessionTime.value = Date.now()
  }
})



</script>
