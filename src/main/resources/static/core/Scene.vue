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
                数据({{ statistic.data.now }}/{{ statistic.data.total }})
                <t-progress
                  theme="line"
                  :percentage="statistic.data.rate"
                  style="width: 100px; display: inline-block"
                />
              </div>
              <div class="t-statistic">
                结构 ({{ statistic.structure.now }}/{{
                  statistic.structure.total
                }})
                <t-progress
                  theme="line"
                  :percentage="statistic.structure.rate"
                  style="width: 100px; display: inline-block"
                />
              </div>

              <t-statistic
                size="small"
                title="耗时"
                :value="statistic.end - statistic.start"
                unit="ms"
              />
            </template>

            {{ currentSceneRunningKey }}
            <template v-if="currentSceneRunningKey.type === 'other'">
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
              {{ currentSchene?.name }}
              <template #suffix>
                <t-icon name="chevron-down" size="16"
              /></template>
            </t-button>
            <t-dropdown-menu>
              <t-dropdown-item @click="uploadSave">修改</t-dropdown-item>
              <t-dropdown-item>删除</t-dropdown-item>
            </t-dropdown-menu>
          </t-dropdown>
        </t-col>
      </t-row>
    </t-header>
    <t-content style="height: calc((100vh - var(--td-comp-size-xxxl)) / 2)">
      <YamlConfigEditor
        style="width: 100%; height: 100%"
        v-model:configuration="currentSchene.configuration"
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
              status !== 'running' && nowSceneRunningFlag.type !== null
            "
          >
            <t-empty title="监测到有进行中的场景执行，是否同步查看日志输出">
              <template #image>
                <t-icon name="system-regulation" />
              </template>
              <template #action>
                <t-button @click="startDbSync">同步查看</t-button>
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
                  :disabled="fetchEventSource === null"
                  @click="terminateSse"
                  ><t-icon name="close-octagon"
                /></t-button>
              </t-popup>
              <t-popup content="重新启动">
                <t-button
                  variant="text"
                  shape="circle"
                  theme="success"
                  :disabled="fetchEventSource !== null"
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
                v-if="fileRefreshFlag === 'new'"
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
                    <span> {{ db_utils.formatFileSize(item.size) }}</span>
                  </t-space>
                  <t-divider layout="vertical" />
                  <t-space align="center" :size="2">
                    <t-icon name="user-time" />
                    <span> {{ db_utils.formatTime(item.time) }}</span>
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
<script>
import YamlConfigEditor from "./components/YamlConfigEditor.vue";
import { computed, inject, ref } from "../libs/Vue";
const { fetchEventSource } = FetchEventSource;
export default {
  name: "Scene",
  components: { YamlConfigEditor },
  props: {
    currentSceneName: String,
    currentSceneRunningKey: Object,
  },
  setup(props) {
    const currentTab = ref("index");
    const allSceneList = inject("allSceneList");
    const currentSchene = (allSceneList.value || []).find(
      (item) => item.name === props.currentSceneName
    );
    const logList = ref([]);
    const statistic = ref({
      data: {
        total: 0,
        now: 0,
        rate: 0,
      },
      structure: {
        total: 0,
        now: 0,
        rate: 0,
      },
      start: 0,
      end: 0,
    });

    const status = ref(null);
    // 当前项目是否运行
    const runningSessionMap = inject("runningSessionMap");

    const nowSceneRunningFlag = computed(() => {
      // 先取runningSessionMap
      const session = runningSessionMap.value[props.currentSceneName];
      if (session) {
        // 获取session id
        const sessionid = sessionStorage.getItem("dbsessionid");
        return {
          ...session,
          type: session.sessionid === sessionid ? "self" : "other",
        };
      }
      return {
        type:
          status.value === "running"
            ? "self"
            : status.value
            ? "self-stop"
            : null,
      };
    });

    return {
      currentTab,
      currentSchene,
      logList,
      statistic,
      fileList: ref([]),
      db_utils: db_utils,
      fileRefreshFlag: ref("init"),
      status,
      nowSceneRunningFlag,
      fetchEventSource: ref(null),
    };
  },
  methods: {
    resetStatistic() {
      this.statistic = {
        data: {
          total: 0,
          now: 0,
          rate: 0,
        },
        structure: {
          total: 0,
          now: 0,
          rate: 0,
        },
        start: 0,
        end: 0,
      };
      this.logList = [];
      this.currentSchene.status = null;
    },
    async startDbSync() {
      this.resetStatistic();
      const headers = {};
      const that = this;
      const sessionid = sessionStorage.getItem("dbsessionid");
      if (sessionid) {
        headers["dbsessionid"] = sessionid;
      }
      try {
        this.fetchEventSource = new FetchEventSource();
        await this.fetchEventSource.fetch("http://localhost:8080/api/dbsync", {
          onmessage(event) {
            that.filterEvent(event.data);
          },
          onerror(event) {
            console.error(event);
            this.$message.error(JSON.stringify(event));
          },
          method: "POST",
          body: JSON.stringify({
            configuration: this.currentSchene.configuration,
            name: this.currentSchene.name,
          }),
          headers: headers,
        });
      } catch (e) {
        console.error(e);
        this.$message.error(JSON.stringify(e));
        this.status = "error";
      }
    },

    filterEvent(event) {
      if (event && event.source?.startsWith("dbsync-")) {
        event.source = event.source.substring(7);
        this.invokeEvent(event);
      }
    },
    invokeEvent(event) {
      switch (event.source) {
        case "running":
          if (this.status !== "running") {
            this.status = "running";
            this.statistic.start = event.timestamp;
            this.currentSchene.status = "running";
          }
          break;
        case "sync":
          const target = event.isDataOrElseStructure
            ? this.statistic.data
            : this.statistic.structure;
          target.total = event.totalCount;
          target.now = event.residueCount;
          target.rate = Math.trunc((target.now / target.total) * 100);
          break;
        case "file":
          this.fileRefreshFlag = "new";
          break;
        case "finish":
          this.status = "finish";

          this.fetchEventSource = null;
          break;
      }
      this.statistic.end = event.timestamp;
      const prefix = `[${new Date(event.timestamp).toLocaleTimeString()}] `;
      const message = this.convertToLogMessage(event);
      for (const line of message.split("\n")) {
        this.logList.push({
          message: prefix + line,
          event,
        });
      }
      // log-container滚动到最下面
      this.$nextTick(() => {
        this.$refs["log-container"].scrollTop =
          this.$refs["log-container"].scrollHeight;
      });
    },
    convertToLogMessage(event) {
      switch (event.source) {
        case "log":
          return event.content;
        case "running":
          return "正在运行...";
        case "sql-gen":
          let message = "";
          for (const item of event.result) {
            message += `-- ${event.tableName} : ${item.sqlType.remark}\n${item.sql}`;
          }
          return message;
        case "file":
          switch (event.type) {
            case "REFRESH":
              return `已刷新文件LATEST标识`;
            case "GENERATE_START":
              return `开始生成文件 ${event.fileName}`;
            default:
              return `写入文件完成`;
          }
        case "sync":
          return `比较表${event.isDataOrElseStructure ? "数据" : "结构"}[${
            event.residueCount
          }/${event.totalCount}${event.isStartOrElseEnd ? "开始" : "结束"}]: ${
            event.tableName
          }`;
        case "finish":
          return `执行完成`;
        default:
          return `未知事件: ${event.source}`;
      }
    },

    uploadSave() {
      $axios
        .post("/api/scene", {
          name: this.currentSchene.name,
          configuration: this.currentSchene.configuration,
        })
        .then(() => {
          this.$message.success("保存成功");
        })
        .catch(() => {
          this.$message.error("保存失败");
        });
    },

    refreshFileList() {
      $axios
        .get("/api/file/all", {
          params: {
            scene: this.currentSceneName,
          },
        })
        .then((res) => {
          this.fileList = res.data;
        });
    },

    downloadFile(filename) {
      $axios
        .get("/api/file/download", {
          params: {
            scene: this.currentSceneName,
            filename,
          },
        })
        .then((res) => {
          const blob = new Blob([res.data]);
          const url = URL.createObjectURL(blob);
          const a = document.createElement("a");
          a.href = url;
          a.download = filename;
          a.click();
          URL.revokeObjectURL(url);
          a.remove();
          //   this.$message.success("下载成功");
        });
    },
    downloadLatestFile() {
      $axios
        .get("/api/file/download/latest", {
          params: {
            scene: this.currentSceneName,
          },
        })
        .then((res) => {
          const blob = new Blob([res.data]);
          const url = URL.createObjectURL(blob);
          const a = document.createElement("a");
          a.href = url;
          a.download = res.headers["filename"];
          a.click();
          URL.revokeObjectURL(url);
          a.remove();
          //   this.$message.success("下载成功");
        })
        .catch((e) => {
          const errorText = e.response?.data?.message || e.message;
          console.error(errorText);
          this.$message.error("下载失败: " + errorText);
        });
    },

    onTabChange(tab) {
      if (tab === "history") {
        if (this.fileRefreshFlag !== "loaded") {
          this.fileRefreshFlag = "loaded";
          this.refreshFileList();
        }
      }
    },

    terminateSse() {
      console.log("terminateSse", this.fetchEventSource);
      if (this.fetchEventSource) {
        this.fetchEventSource.abort();
        this.fetchEventSource = null;
      }
    },
  },
};
</script>
