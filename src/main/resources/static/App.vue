<template>
  <t-layout>
    <t-aside style="height: 100vh">
      <t-menu
        theme="light"
        :value="currentScene"
        style="margin-right: 50px; border-right: 1px solid #eee"
      >
        <template #logo>
          <h2 style="font-weight: bold">数据库同步工具</h2>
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
        <template v-if="currentScene">
          <scene
            :currentSceneName="currentScene"
            :key="currentScene + '_' + currentSceneRunningKey.sessionid"
            :currentSceneRunningKey="currentSceneRunningKey"
          />
        </template>
        <template v-else>
          <t-empty title="请选择相应场景"> </t-empty>
        </template>
      </t-content>
    </t-layout>
  </t-layout>
</template>

<script>
import Demo from "./Demo.vue";
import Scene from "./core/Scene.vue";
import { computed, provide, reactive, ref, watch } from "./libs/Vue";

const { useLocalStorage, useSessionStorage } = VueUse;
export default {
  components: { Demo, Scene },
  name: "App",
  setup() {
    const sceneList = useLocalSceneList();
    const currentScene = useSessionStorage("currentScene");
    const operateIndex = ref(-1);
    const remoteSceneList = ref([]);
    const allSceneList = computed(() => {
      const total = [];
      const map = {};

      remoteSceneList.value.forEach((scene) => {
        scene.remote = true;
        total.push(scene);
        map[scene.name] = scene;
      });

      sceneList.value.forEach((scene) => {
        const remote = map[scene.name];
        if (remote && remote.remote) {
          remote.local = scene;
        } else {
          total.push(scene);
          map[scene.name] = scene;
        }
      });
      return total;
    });

    const runningSessionMap = reactive({});
    const sessionTime = ref(Date.now());

    const currentSceneRunningKey = ref({});
    watch(
      [() => currentScene.value, () => runningSessionMap],
      ([nowScene, nowRunningSessionMap]) => {
        if (nowScene) {
          const session = nowRunningSessionMap[nowScene];
          currentSceneRunningKey.value = session
            ? {
                ...session,
                type: session.sessionid === sessionid ? "self" : "other",
              }
            : {};
        } else {
          currentSceneRunningKey.value = {};
        }
        console.log("currentSceneRunningKey", {
          ...currentSceneRunningKey.value,
        });
      },
      {
        immediate: true,
        deep: true,
      }
    );
    return {
      sceneList,
      currentScene,
      remoteSceneList,
      allSceneList,
      operateIndex,
      runningSessionMap,
      timer: null,
      lastAsyncEnd: false,
      sessionTime,
      currentSceneRunningKey,
    };
  },
  provide() {
    return {
      allSceneList: computed(() => this.allSceneList),
      runningSessionMap: computed(() => this.runningSessionMap),
    };
  },
  methods: {
    addScene() {
      console.log("scene", this.sceneList);
      this.sceneList.push({
        name: "场景" + (this.sceneList.length + 1),
      });
    },

    requestRemoteSceneList() {
      $axios.get("/api/scene/all").then((res) => {
        this.remoteSceneList = res.data;
      });
    },
    refreshRunningSessionMap() {
      $axios.get("/api/running").then((res) => {
        this.runningSessionMap = res.data;
        this.sessionTime = Date.now();
      });
    },
  },
  mounted() {
    this.requestRemoteSceneList();
    this.timer = setInterval(() => {
      this.refreshRunningSessionMap();
    }, 5000);
  },
  beforeDestroy() {
    clearInterval(this.timer);
  },
};
</script>
