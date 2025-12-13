<template>
    <ModuleBase :module-list="moduleList">
        <template #center-status>
            <template v-if="$scene.status">
                <div>
                    <div>数据({{ statistics.data.now }}/{{ statistics.data.total }})</div>
                    <t-progress
                        theme="line"
                        :percentage="statistics.data.rate"
                        style="width: 100px; display: inline-block"
                    />
                </div>
                <div>
                    <div>
                        结构 ({{ statistics.structure.now }}/{{ statistics.structure.total }})
                    </div>
                    <t-progress
                        theme="line"
                        :percentage="statistics.structure.rate"
                        style="width: 100px; display: inline-block"
                    />
                </div>

                <div class="min-w-[100px]">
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
                    <template v-else> {{ currentSceneRunningKey.execIpAddr }}正在执行中 </template>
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
        </template>

        <template #right-action>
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
        </template>

        <template #default>
            <t-layout class="h-full w-full">
                <t-content class="h-[60%]">
                    <scene-config-container
                        v-model:configuration="localSceneConfiguration"
                        v-model:runtime-configuration="runtimeSceneConfiguration"
                    />
                </t-content>
                <t-content class="h-[40%]" style="border-top: 1px solid #e5e5e5; background: white">
                    <t-layout class="h-full w-full">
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
                                    @click="clickToLookupFileContent(item.filename, $event)"
                                >
                                    <t-list-item-meta>
                                        <template #title>
                                            <t-typography-text
                                                strong
                                                ellipsis
                                                :class="{
                                                    latest: item.filename?.includes('●latest●'),
                                                }"
                                                >{{ item.filename }}</t-typography-text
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
                                    <template #action>
                                        <scene-file-down-action :filename="item.filename" />
                                    </template>
                                </t-list-item>
                            </t-list>
                        </t-content>
                    </t-layout>
                </t-content>
            </t-layout>
        </template>

        <template #float-action v-if="$scene.status !== null">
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
        </template>

        <template #corner-action>
            <t-button @click="showReadMe = true" variant="text" shape="circle">
                <template #icon
                    ><questionnaire-double-icon
                        :fill-color="'transparent'"
                        :stroke-color="'currentColor'"
                        :stroke-width="2"
                    />
                </template>
            </t-button>
        </template>
    </ModuleBase>

    <t-dialog
        v-model:visible="fileQuickLookup.visible"
        width="60vw"
        :destroy-on-close="true"
        :footer="false"
        :close-btn="false"
        :header="fileQuickLookup.filename"
    >
        <scene-file-lookup-modal
            :content="fileQuickLookup.content"
            :filename="fileQuickLookup.filename"
        />
    </t-dialog>
    <t-dialog v-model:visible="showReadMe" width="60vw" header="规则语法介绍" :footer="false">
        <read-me />
    </t-dialog>
</template>
<script setup lang="ts">
import { $scene, type RuntimeConfiguration, type SceneInstance } from '@/store/scene'
import { computed, provide, ref, toValue, useTemplateRef, watch } from 'vue'
import {
    CloseOctagonIcon,
    QuestionnaireDoubleIcon,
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
import { MessagePlugin } from 'tdesign-vue-next'
import { useLocalStorage } from '@vueuse/core'
import { $isAdminMode } from '@/store/visit.ts'
import SceneFileLookupModal from '@/core/composite/SceneFileLookupModal.vue'
import SceneLogContainer from '@/core/composite/SceneLogContainer.vue'
import SceneConfigContainer from '@/core/composite/SceneConfigContainer.vue'
import SceneFileDownAction from '@/core/composite/SceneFileDownAction.vue'
import ModuleBase from '@/modules/ModuleBase.vue'
import type { ModuleConfig } from '@/modules/type.ts'
import ReadMe from '@/core/readme/ReadMe.vue'

const moduleList: ModuleConfig[] = [
    {
        lookup: 'QL',
        desc: 'SQL脚本',
        language: 'sql',
    },
]

const emit = defineEmits(['run-trigger'])
const initConfiguration = ref($scene.value.configuration)
const localSceneConfiguration = ref($scene.value.configuration)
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
const { fileList, refreshFileList, downloadFile } = useFileOperation({
    sceneId: $scene.value.id,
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
function clickToLookupFileContent(filename: string, event: PointerEvent) {
    const eventTarget = event.target as HTMLElement
    if (eventTarget && eventTarget.closest('.t-button')) {
        return
    }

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
            fileQuickLookup.value.visible = true
        })
}
provide('downloadFile', downloadFile)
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

// ======================= 文档 =======================
const showReadMe = ref<boolean>(false)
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

    :deep(.t-typography) {
        margin: 4px 0 !important;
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
