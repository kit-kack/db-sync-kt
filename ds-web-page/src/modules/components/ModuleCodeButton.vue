<template>
    <t-dropdown :options="options" :minColumnWidth="280" @click="clickDropdownItem" trigger="click">
        <AdminAction>
            <t-button variant="text" shape="circle">
                <template #icon>
                    <RiSpaceShipLine size="16" />
                </template>
            </t-button>
        </AdminAction>
    </t-dropdown>
    <t-dialog
        v-model:visible="showModuleCodeDialog"
        width="40vw"
        :destroy-on-close="true"
        :close-btn="false"
        confirm-btn="保存"
        @confirm="saveModuleCode"
    >
        <template #header>
            <t-space align="center">
                {{ nowShowModule.lookup }} - {{ nowShowModule.desc }}
                <t-tag size="small">{{ nowShowModule.language }}</t-tag>
            </t-space>
        </template>
        <CodeEditor
            :language="nowShowModule.language"
            v-model:value="nowShowModule.code"
            class="h-[50vh]!"
        />
    </t-dialog>

    <t-dialog
        v-model:visible="showModuleProfileSaveDialog"
        width="40vw"
        :destroy-on-close="true"
        :close-btn="false"
        confirm-btn="确定"
        @confirm="saveProfile"
    >
        <template #header>新建或覆盖方案</template>
        <t-auto-complete :options="allProfileList" v-model="profileName" />
    </t-dialog>
</template>

<script lang="ts" setup>
import { computed, h, ref, toValue } from 'vue'
import type { LookupConfig, LookupGroup } from '../type'
import type { DropdownOption } from 'tdesign-vue-next'
import CodeEditor from '@/components/CodeEditor.vue'
import { RiCodepenLine, RiHeartAdd2Line, RiSpaceShipLine } from '@remixicon/vue'
import { $axios } from '@/utils/init-axios'
import { $module, $scene } from '@/store/scene'
import AdminAction from '@/components/AdminAction.vue'
import NotificationPlugin from 'tdesign-vue-next/es/notification/plugin'

const props = defineProps<{
    group: LookupGroup<string>
}>()

type ActionItem = DropdownOption & {
    type: 'config' | 'profile'
}

const options = computed<ActionItem[]>(() => {
    const list: ActionItem[] = []
    list.push(
        ...Object.values(props.group.lookups).map(
            (module) =>
                ({
                    content: module.lookup + ' - ' + module.desc,
                    value: module.lookup,
                    type: 'config',
                    prefixIcon: () => h(RiCodepenLine, { size: '16' }),
                }) as ActionItem,
        ),
    )
    list.push({
        content: '保存方案',
        value: -1,
        type: 'profile',
        prefixIcon: () => h(RiHeartAdd2Line, { size: '16' }),
    })

    return list
})

function clickDropdownItem(item: ActionItem) {
    if (item.type === 'config') {
        openModuleCodeDialog(item)
    } else if (item.type === 'profile') {
        openModuleProfileSaveDialog()
    }
}

// ========================== 保存代码配置 =================================

const showModuleCodeDialog = ref(false)
const nowShowModule = ref<LookupConfig & { code?: string }>({
    code: '',
    language: '',
    desc: '',
    lookup: '',
})

function openModuleCodeDialog(item: DropdownOption) {
    nowShowModule.value = props.group.lookups[item.value as string]!
    nowShowModule.value.code = ''

    $axios
        .post('/api/template/view', {
            sceneId: toValue($scene).id,
            domain: toValue($module),
            ...nowShowModule.value,
        })
        .then((res) => {
            if (res.data) {
                nowShowModule.value = {
                    ...res.data,
                    language: res.data.language || nowShowModule.value.language,
                }
            }
            showModuleCodeDialog.value = true
        })
}
function saveModuleCode() {
    $axios
        .post('/api/template/edit', {
            sceneId: toValue($scene).id,
            domain: toValue($module),
            ...nowShowModule.value,
            language: nowShowModule.value.language,
        })
        .then(() => {
            showModuleCodeDialog.value = false
        })
}

// ========================== 保存方案 =================================
const showModuleProfileSaveDialog = ref(false)
const allProfileList = ref<string[]>([])
const profileName = ref('')
function openModuleProfileSaveDialog() {
    $axios
        .get('/api/template/allProfile', {
            params: {
                domain: toValue($module),
            },
        })
        .then((res) => {
            allProfileList.value = res.data
            const profile = ($scene.value.moduleList || [])[0]?.profile || ''
            profileName.value = profile
            showModuleProfileSaveDialog.value = true
        })
}

function saveProfile() {
    const profile = toValue(profileName).trim()
    if (profile === 'DEFAULT') {
        NotificationPlugin.warning({
            title: '校验方案名称',
            content: '方案名称不能为DEFAULT（内置默认方案，后续版本升级内容可能被覆盖）',
            placement: 'bottom-right',
        })

        return
    }
    if (profile === '') {
        NotificationPlugin.warning({
            title: '校验方案名称',
            content: '方案名称不能为空',
            placement: 'bottom-right',
        })

        return
    }
    $axios
        .post('/api/template/saveAsProfile', null, {
            params: {
                sceneId: toValue($scene).id,
                domain: toValue($module),
                templateProfileToAdd: profile,
            },
        })
        .then((res) => {
            console.log(res.data, 'xx')
            showModuleProfileSaveDialog.value = false
        })
}
</script>

<style></style>
