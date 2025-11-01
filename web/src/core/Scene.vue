<template>
    <t-layout style="height: 100%; width: 100%" class="scene-container">
        <t-header
            style="
                width: 100%;
                position: relative;
                border-bottom: 1px solid #e5e5e5;
                border-radius: 2px;
            "
            class="flex-center"
        >
            <t-popup destroy-on-close>
                <t-button variant="text" style="position: absolute; left: 0">
                    {{ $scene.name }} {{ $scene.status }}
                    <template #suffix>
                        <chevron-down-icon
                            :fill-color="'transparent'"
                            :stroke-color="'currentColor'"
                            :stroke-width="2"
                    /></template>
                </t-button>
                <!-- <div slot="content">触发元素是指触发浮层内容显示的元素</div> -->
                <template #content>
                    <scene-select />
                </template>
            </t-popup>
            <t-space style="position: absolute; right: 20px">
                <t-tooltip content="还原配置" v-if="configurationHasChange">
                    <t-button
                        theme="default"
                        shape="circle"
                        @click="localSceneConfiguration = initConfiguration"
                    >
                        <template #icon>
                            <rollback-icon
                                :fill-color="'transparent'"
                                :stroke-color="'currentColor'"
                                :stroke-width="2"
                            /> </template
                    ></t-button>
                </t-tooltip>
                <t-tooltip content="上传配置" v-if="$isAdminMode && configurationHasChange">
                    <t-button theme="default" shape="circle" @click="uploadConfiguration">
                        <template #icon>
                            <upload-icon
                                :fill-color="'transparent'"
                                :stroke-color="'currentColor'"
                                :stroke-width="2"
                            /> </template
                    ></t-button>
                </t-tooltip>

                <t-tooltip content="个性化" v-if="$isAdminMode">
                    <t-button
                        theme="default"
                        variant="text"
                        shape="circle"
                        @click="openSceneDetails"
                    >
                        <template #icon>
                            <app-icon
                                :fill-color="'transparent'"
                                :stroke-color="'currentColor'"
                                :stroke-width="2"
                            /> </template
                    ></t-button>
                </t-tooltip>
            </t-space>
            <t-space
                align="center"
                class="db-statistic"
                style="padding: 2px 4px; border-radius: 4px"
            >
                <template v-if="$scene.status">
                    <div class="t-statistic">
                        <div>数据({{ statistics.data.now }}/{{ statistics.data.total }})</div>
                        <t-progress
                            theme="line"
                            :percentage="statistics.data.rate"
                            style="width: 100px; display: inline-block"
                        />
                    </div>
                    <div class="t-statistic">
                        <div>
                            结构 ({{ statistics.structure.now }}/{{ statistics.structure.total }})
                        </div>
                        <t-progress
                            theme="line"
                            :percentage="statistics.structure.rate"
                            style="width: 100px; display: inline-block"
                        />
                    </div>

                    <div class="t-statistic" style="min-width: 100px">
                        <div>耗时</div>
                        <div>{{ totalElapsedTime }}</div>
                    </div>
                </template>

                <template
                    v-if="
                        currentSceneRunningKey.type === 'other' ||
                        (currentSceneRunningKey.type === 'self' &&
                            ($scene.status === null || currentSceneRunningKey.sessionCount!! > 1))
                    "
                >
                    <t-tag type="primary">
                        <template v-if="currentSceneRunningKey.sessionCount!! > 1">
                            {{ currentSceneRunningKey.sessionCount!! }}个会话同步监听中
                        </template>
                        <template v-else>
                            {{ currentSceneRunningKey.execIpAddr }}正在执行中
                        </template>
                        <template #icon>
                            <t-tooltip :content="'会话ID：' + currentSceneRunningKey.sessionId">
                                <user-icon
                                    :fill-color="'transparent'"
                                    :stroke-color="'currentColor'"
                                    :stroke-width="2"
                                />
                            </t-tooltip>
                        </template>
                    </t-tag>
                </template>
                <template #separator>
                    <t-divider layout="vertical" />
                </template>
            </t-space>
        </t-header>
        <t-content style="height: calc((100vh - var(--td-comp-size-xxxl)) * 0.6)">
            <scene-config-container
                v-model:configuration="localSceneConfiguration"
                v-model:runtime-configuration="runtimeSceneConfiguration"
            />
        </t-content>
        <t-content
            style="
                height: calc((100vh - var(--td-comp-size-xxxl)) * 0.4);
                border-top: 1px solid #e5e5e5;
                background: white;
            "
        >
            <t-layout style="height: 100%">
                <t-aside
                    :style="{
                        height: '100%',
                        padding: '10px',
                        borderRight: '1px solid #e5e5e5',
                        width: fileList.length > 0 ? '70%' : '100%',
                    }"
                >
                    <scene-log-container
                        :log-list="logList"
                        ref="scene-log-container"
                        @start="startDbSync"
                        @stop="stopDbSync"
                    />
                </t-aside>
                <t-content
                    v-if="fileList.length > 0"
                    style="height: 100%; padding: 10px; background: white"
                >
                    <t-list class="file-item-container" style="height: 100%">
                        <t-list-item
                            v-for="item in fileList"
                            :key="item.filename"
                            class="file-item"
                            @click="clickToLookupFileContent(item.filename)"
                        >
                            <t-list-item-meta>
                                <template #title>
                                    <span
                                        :class="{ latest: item.filename?.includes('●latest●') }"
                                        >{{ item.filename }}</span
                                    >
                                </template>
                                <template #description>
                                    <div class="file-meta">
                                        <span> {{ formatFileSize(item.size) }}</span>
                                    </div>
                                    <t-divider layout="vertical" />
                                    <div class="file-meta">
                                        <user-time-icon
                                            :fill-color="'transparent'"
                                            :stroke-color="'currentColor'"
                                            :stroke-width="2"
                                        />
                                        <span> {{ formatTime(item.time) }}</span>
                                    </div>
                                </template>
                            </t-list-item-meta>
                        </t-list-item>
                    </t-list>
                </t-content>
            </t-layout>
        </t-content>

        <div v-if="$scene.status !== null" class="db-sync-btn-container">
            <t-space
                align="center"
                style="
                    height: calc(100% - 10px);
                    border-radius: 4px;
                    padding: 4px;
                    margin: 5px;
                    background-color: #fff;
                    box-shadow:
                        rgba(50, 50, 105, 0.15) 0 2px 5px 0,
                        rgba(0, 0, 0, 0.05) 0 1px 1px 0;
                "
            >
                <t-popup content="结束">
                    <t-button
                        variant="text"
                        shape="circle"
                        theme="danger"
                        :disabled="$scene.status !== DbSyncStatus.RUNNING"
                        @click="stopDbSync"
                        ><close-octagon-icon
                            :fill-color="'transparent'"
                            :stroke-color="'currentColor'"
                            :stroke-width="2"
                    /></t-button>
                </t-popup>
                <t-popup content="重新启动">
                    <t-button
                        variant="text"
                        shape="circle"
                        theme="success"
                        :disabled="$scene.status === DbSyncStatus.RUNNING"
                        @click="startDbSync"
                        ><replay-icon
                            :fill-color="'transparent'"
                            :stroke-color="'currentColor'"
                            :stroke-width="2"
                    /></t-button>
                </t-popup>
                <t-popup content="刷新文件列表">
                    <t-button
                        variant="text"
                        shape="circle"
                        theme="primary"
                        :disabled="fileList.length === 0"
                        @click="refreshFileList"
                        ><refresh-icon
                            :fill-color="'transparent'"
                            :stroke-color="'currentColor'"
                            :stroke-width="2"
                    /></t-button>
                </t-popup>
            </t-space>
        </div>
    </t-layout>
    <t-dialog
        v-model:visible="fileQuickLookup.visible"
        width="60vw"
        :destroy-on-close="true"
        :footer="false"
        :close-btn="false"
    >
        <template #header>
            <t-space align="center">
                <span>{{ fileQuickLookup.filename }}</span>
                <t-dropdown
                    :minColumnWidth="180"
                    @click="doDownloadFileWithAlias"
                    :options="fileDownloadNameList.map((f) => ({ content: f, value: f }))"
                >
                    <t-button
                        variant="text"
                        shape="circle"
                        @click="downloadFile(fileQuickLookup.filename)"
                    >
                        <download-icon
                            :fill-color="'transparent'"
                            :stroke-color="'currentColor'"
                            :stroke-width="2"
                            style="margin-right: 0 !important"
                    /></t-button>
                </t-dropdown>
            </t-space>
        </template>
        <scene-file-lookup-modal :content="fileQuickLookup.content" />
    </t-dialog>
    <t-dialog
        v-model:visible="sceneDetails.visible"
        width="40vw"
        :destroy-on-close="true"
        :header="false"
        :close-btn="false"
        confirm-btn="保存"
        @confirm="confirmModifyScene"
    >
        <template #header> 场景个性化 </template>
        <SceneDetailModal :detail="sceneDetails" />
    </t-dialog>
</template>
<script setup lang="ts">
import {
    $scene,
    type RuntimeConfiguration,
    type SceneDetails,
    type SceneInstance,
} from '@/store/scene'
import { computed, ref, toValue, useTemplateRef, watch } from 'vue'
import {
    AppIcon,
    ChevronDownIcon,
    CloseOctagonIcon,
    DownloadIcon,
    RefreshIcon,
    ReplayIcon,
    RollbackIcon,
    UploadIcon,
    UserIcon,
    UserTimeIcon,
} from 'tdesign-icons-vue-next'
import { useFileOperation } from '@/store/file'
import { DbSyncStatus, FileRefreshFlag, useDbSyncOperation } from '@/store/db-sync'
import { formatDiffTime, formatFileSize, formatTime } from '@/utils/misc'
import { $axios } from '@/utils/init-axios'
import { type DropdownOption, MessagePlugin } from 'tdesign-vue-next'
import SceneDetailModal from '@/core/composite/SceneDetailModal.vue'
import SceneSelect from '@/core/SceneSelect.vue'
import { useLocalStorage, useTitle } from '@vueuse/core'
import { $isAdminMode } from '@/store/visit.ts'
import SceneFileLookupModal from '@/core/composite/SceneFileLookupModal.vue'
import SceneLogContainer from '@/core/composite/SceneLogContainer.vue'
import SceneConfigContainer from '@/core/composite/SceneConfigContainer.vue'

const emit = defineEmits(['run-trigger'])
const initConfiguration = ref($scene.value.configuration)
const localSceneConfiguration = useLocalStorage<string>(
    `local-conf-${toValue($scene).id}`,
    initConfiguration.value,
    {
        writeDefaults: true,
    },
)
const runtimeSceneConfiguration = useLocalStorage<RuntimeConfiguration>(
    `local-runtime-conf-${toValue($scene).id}`,
    {
        enabled: false,
        rules: {},
    },
    {
        writeDefaults: true,
    },
)
const configurationHasChange = computed(
    () => localSceneConfiguration.value !== initConfiguration.value,
)

const currentSceneName = computed(() => $scene.value.name)

const currentSceneRunningKey = computed(() => $scene.value.runningSessionKey)

// ======================= 日志列表 =======================
const sceneLogContainerRef =
    useTemplateRef<InstanceType<typeof SceneLogContainer>>('scene-log-container')

// ======================= 文件管理 =======================
const { fileList, refreshFileList, downloadFile, downloadLatestFile } = useFileOperation({
    sceneName: currentSceneName.value,
})
const fileQuickLookup = ref<{
    filename: string
    visible: boolean
    content: string
}>({
    filename: '',
    visible: false,
    content: '',
})
const fileDownloadNameList = ref<string[]>([])
function clickToLookupFileContent(filename: string) {
    fileQuickLookup.value.filename = filename
    fileQuickLookup.value.visible = false
    $axios
        .get('/api/file/content', {
            params: {
                scene: currentSceneName.value,
                filename,
            },
        })
        .then((res) => {
            fileQuickLookup.value.content = res.data as string

            // 分析filename 格式为 [yyyy-MM-dd]-(identifier)-[kind].sql
            const list = filename.split('-')
            if (list.length !== 5) {
                fileDownloadNameList.value = []
            } else {
                const date = list[0] + '-' + list[1] + '-' + list[2]
                fileDownloadNameList.value = [`${list[4]}`, `${date}.sql`, `${date}-${list[4]}`]
            }

            fileQuickLookup.value.visible = true
        })
}

function doDownloadFileWithAlias(dropdownOption: DropdownOption) {
    downloadFile(fileQuickLookup.value.filename, dropdownOption.value as string)
}

// ======================= 数据库同步执行操作 =======================
const { logList, statistics, fileRefreshFlag, startDbSync, stopDbSync } = useDbSyncOperation({
    logContainerRef: sceneLogContainerRef,
    emit,
    configuration: localSceneConfiguration,
    runtimeSceneConfiguration,
})
watch(
    () => fileRefreshFlag.value,
    (flag) => {
        if (flag !== FileRefreshFlag.LOADED) {
            fileRefreshFlag.value = FileRefreshFlag.LOADED
            refreshFileList()
        }
    },
)

const totalElapsedTime = computed(() =>
    formatDiffTime(statistics.value.end - statistics.value.start),
)

// ======================= 场景自定义配置操作 =======================
const sceneDetails = ref<SceneDetails>({
    id: $scene.value.id,
    name: currentSceneName.value,
    bgId: $scene.value.bgId,
    policy: $scene.value.policy || 'draft',
})

function openSceneDetails() {
    sceneDetails.value = {
        ...toValue($scene),
        policy: $scene.value.policy || 'draft',
        visible: true,
    }
}

function confirmModifyScene() {
    const obj = {
        name: sceneDetails.value.name,
        bgId: sceneDetails.value.bgId,
        policy: sceneDetails.value.policy || 'draft',
    }
    updateScene(obj).then(() => {
        $scene.value.name = obj.name
        $scene.value.bgId = obj.bgId
        $scene.value.policy = obj.policy
        sceneDetails.value.visible = false
    })
}
function updateScene(scene: Partial<SceneInstance>) {
    return $axios.post('/api/scene', {
        ...scene,
        id: $scene.value.id,
    })
}
function uploadConfiguration() {
    const newConfiguration = localSceneConfiguration.value
    updateScene({
        configuration: newConfiguration,
    }).then(() => {
        $scene.value.configuration = newConfiguration
        initConfiguration.value = newConfiguration
        MessagePlugin.success('上传成功')
    })
}

// ======================= 标题 =======================
useTitle(`【${$scene.value.name}】数据库同步工具`)
</script>

<style scoped lang="scss">
.file-item {
    border: 1px solid #ccc;
    border-radius: 4px;
    margin-bottom: 5px;
    padding: 4px 8px;

    :deep(.t-list-item__meta-description) {
        margin: 2px 0;
        font-size: 12px;
    }

    &:hover {
        background-color: #f5f5f5;
    }

    .latest {
        font-weight: bold;
        color: #70a1ff;
    }
}

.file-meta {
    display: inline-block;

    > svg {
        margin-right: 2px;
    }

    > * {
        vertical-align: middle;
    }
}

.db-sync-btn-container {
    position: fixed;
    bottom: 40px;
    left: 50%;
    transform: translate(-50%);
}

.file-item-title {
    svg {
        opacity: 0;
        transition: all 1s;
    }
    &:hover {
        svg {
            opacity: 1;
        }
    }
}
</style>
