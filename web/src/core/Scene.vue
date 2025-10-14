<template>
  <t-layout style="height: 100%">
    <t-header style="width: 100%">
      <t-row
        style="
          height: 100%;
          line-height: calc(var(--td-comp-size-xxxl));
          padding: 0 5px;
        "
      >
        <t-col
          :span="4"
          style="
            display: flex;
            align-items: center;
            justify-content: start;
            height: 100%;
          "
        >
          <t-space align="center" class="db-statistic">
            <template v-if="status">
              <div class="t-statistic">
                数据({{ statistics.data.now }}/{{ statistics.data.total }})
                <t-progress
                  theme="line"
                  :percentage="statistics.data.rate"
                  style="width: 100px; display: inline-block"
                />
              </div>
              <div class="t-statistic">
                结构 ({{ statistics.structure.now }}/{{
                  statistics.structure.total
                }})
                <t-progress
                  theme="line"
                  :percentage="statistics.structure.rate"
                  style="width: 100px; display: inline-block"
                />
              </div>

              <t-statistic
                size="small"
                title="耗时"
                :value="statistics.end - statistics.start"
                unit="ms"
              />
            </template>

            <template
              v-if="
                currentSceneRunningKey.type === 'other' ||
                (currentSceneRunningKey.type === 'self' && status !== DbSyncStatus.RUNNING)
              "
            >
              <t-tag type="primary"
                >{{ currentSceneRunningKey.execIpAddr }}正在执行中

                <template #icon>
                  <t-tooltip
                    :content="'会话ID：' + currentSceneRunningKey.sessionId"
                  >
                    <t-icon name="user" />
                  </t-tooltip>
                </template>
              </t-tag>
            </template>
            <template #separator>
              <t-divider layout="vertical" />
            </template>
          </t-space>
          <div></div>
        </t-col>
        <t-col
          :span="4"
          :offset="4"
          style="
            display: flex;
            align-items: center;
            justify-content: end;
            height: 100%;
          "
        >
          <t-dropdown :max-height="400" :min-column-width="88">
            <t-button variant="text">
              {{ $scene.name }}
              <template #suffix>
                <t-icon name="chevron-down" size="16"
              /></template>
            </t-button>
            <t-dropdown-menu>
              <t-dropdown-item @click="saveScene">修改</t-dropdown-item>
              <t-dropdown-item>删除</t-dropdown-item>
            </t-dropdown-menu>
          </t-dropdown>
        </t-col>
      </t-row>
    </t-header>
    <t-content style="height: calc((100vh - var(--td-comp-size-xxxl)) / 2)">
      <YamlConfigEditor
        style="width: 100%; height: 100%"
        v-model:configuration="$scene.configuration"
      />
    </t-content>
    <t-content style="height: calc((100vh - var(--td-comp-size-xxxl)) / 2)">
      <t-tabs v-model="currentTab" style="height: 100%" @change="onTabChange">
        <t-tab-panel
          value="index"
          style="height: 100%"
          :destroy-on-hide="false"
        >
          <template #label> 运行时日志 </template>
          <div
            class="log-container"
            ref="log-container"
            style="
              overflow: auto;
              height: calc(100% - 20px);
              width: calc(100vw - 232px - 20px);
              padding: 10px;
              margin-bottom: 10px;
            "
            v-if="logList.length > 0"
          >
            <div
              v-for="item in logList"
              :class="['log-item', item.event?.source]"
            >
              {{ item.message }}
            </div>
          </div>
          <div
            class="flex-center"
            v-else-if="
              status !== DbSyncStatus.RUNNING && currentSceneRunningKey.type != null
            "
          >
            <t-empty
              :title="
                currentSceneRunningKey.type === 'self'
                  ? '当前场景运行操作来自于当前会话，你可进行下面操作'
                  : '监测到有进行中的场景执行，是否同步查看日志输出'
              "
            >
              <template #image>
                <t-icon name="system-regulation" />
              </template>
              <template #action>
                <t-space>
                  <t-button @click="startDbSync">同步查看</t-button>
                  <t-button theme="danger" @click="startDbSync">终止</t-button>
                </t-space>
              </template>
            </t-empty>
          </div>
          <div class="flex-center" v-else>
            <t-empty
              title="这个世界貌似很安静唉，不如试试下面的按钮，热闹起来！"
            >
              <template #image>
                <t-icon name="unhappy" />
              </template>
              <template #action>
                <t-button @click="startDbSync">启动</t-button>
              </template>
            </t-empty>
          </div>

          <div
            v-if="logList.length > 0"
            style="
              position: fixed;
              bottom: 40px;
              right: calc(50vw - 232px);
              transform: translateX(-30%);
            "
          >
            <t-space
              align="center"
              style="
                height: calc(100% - 10px);
                border-radius: 4px;
                padding: 4px;
                margin: 5px;
                background-color: #fff;
                box-shadow: rgba(50, 50, 105, 0.15) 0 2px 5px 0,
                  rgba(0, 0, 0, 0.05) 0 1px 1px 0;
              "
            >
              <t-popup content="结束">
                <t-button
                  variant="text"
                  shape="circle"
                  theme="danger"
                  :disabled="status !== DbSyncStatus.RUNNING"
                  @click="stopDbSync"
                  ><t-icon name="close-octagon"
                /></t-button>
              </t-popup>
              <t-popup content="重新启动">
                <t-button
                  variant="text"
                  shape="circle"
                  theme="success"
                  :disabled="status === DbSyncStatus.RUNNING "
                  @click="startDbSync"
                  ><t-icon name="replay"
                /></t-button>
              </t-popup>
              <t-popup content="下载最新文件">
                <t-button
                  variant="text"
                  shape="circle"
                  theme="primary"
                  @click="downloadLatestFile"
                  ><t-icon name="file-download"
                /></t-button>
              </t-popup>
            </t-space>
          </div>
        </t-tab-panel>
        <t-tab-panel value="history" :destroy-on-hide="false">
          <template #label>
            <t-space align="center" size="small">
              历史生成文件<t-tag
                v-if="fileRefreshFlag === FileRefreshFlag.NEW"
                theme="primary"
                variant="light-outline"
                size="small"
                >new</t-tag
              >
            </t-space>
          </template>
          <t-list :split="true" size="small" style="height: 80%">
            <t-list-item v-for="item in fileList" :key="item.filename">
              <t-list-item-meta :title="item.filename">
                <template #description>
                  <t-space align="center" :size="2">
                    <t-icon name="file" />
                    <span> {{ formatFileSize(item.size) }}</span>
                  </t-space>
                  <t-divider layout="vertical" />
                  <t-space align="center" :size="2">
                    <t-icon name="user-time" />
                    <span> {{ formatTime(item.time) }}</span>
                  </t-space>
                </template>
              </t-list-item-meta>
              <template #action>
                <t-button variant="text" @click="downloadFile(item.filename)"
                  ><t-icon name="download"
                /></t-button>
              </template>
            </t-list-item>
          </t-list>
        </t-tab-panel>
      </t-tabs>
    </t-content>
  </t-layout>
</template>
<script setup lang="ts">
import YamlConfigEditor from "./components/YamlConfigEditor.vue";
import {$scene, type RunningSessionKey} from "@/store/scene";
import {computed, type ComputedRef, inject, ref, useTemplateRef} from "vue";
import {useFileOperation} from "@/store/file";
import {DbSyncStatus, FileRefreshFlag, useDbSyncOperation} from "@/store/db-sync";
import {formatFileSize, formatTime} from "@/utils/misc";
import {$axios} from "@/utils/init-axios";
import {MessagePlugin} from "tdesign-vue-next";


const props = defineProps<{
  currentSceneName: string,
  currentSceneRunningKey: RunningSessionKey
}>()
const emit = defineEmits(['run-trigger'])
const currentTab = ref('index')


// ======================= 日志列表 =======================
const logContainerRef = useTemplateRef<HTMLDivElement>("log-container")


// ======================= 文件管理 =======================
const {fileList,refreshFileList,downloadFile,downloadLatestFile} = useFileOperation({
  sceneName: props.currentSceneName
})

// ======================= 数据库同步执行操作 =======================
const {logList,statistics,status,fileRefreshFlag,startDbSync,stopDbSync} = useDbSyncOperation({
  logContainerRef,
  currentSceneRunningKey:props.currentSceneRunningKey,
  emit
})


function onTabChange(tab: string){
  if (tab === "history") {
    if (fileRefreshFlag.value !== FileRefreshFlag.LOADED) {
      fileRefreshFlag.value = FileRefreshFlag.LOADED;
      refreshFileList();
    }
  }
}


function saveScene(){
  $axios.post("/api/scene",{
    name: $scene.value.name,
    configuration: $scene.value.configuration
  }).then(()=> MessagePlugin.success("保存成功"))
    .catch(()=> MessagePlugin.error("保存失败"))
}

</script>
