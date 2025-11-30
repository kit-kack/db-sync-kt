<template>
    <t-layout style="width: 100%; height: 100%; position: relative">
        <t-aside
            :style="{
                width: activateSceneConfigAside ? '70%' : '100%',
            }"
        >
            <CodeEditor v-model:value="configuration" language="yaml" />
            <t-tooltip content="使用搜索匹配">
                <t-button
                    class="runtime-configuration-btn"
                    :variant="activateSceneConfigAside ? 'base' : 'text'"
                    shape="circle"
                    v-if="supportSceneRuntimeConfig"
                    @click="doControlRuntimeConfEnable"
                >
                    <template #icon>
                        <svg
                            xmlns="http://www.w3.org/2000/svg"
                            viewBox="0 0 24 24"
                            width="1.3em"
                            height="1.3em"
                            fill="currentColor"
                        >
                            <path
                                d="M22.3135 20.8994L20.8994 22.3134L18.0713 19.4853L19.4854 18.0712L22.3135 20.8994ZM11 1.99995C11.2639 1.99995 11.525 2.01379 11.7832 2.03608C11.4424 2.63463 11.202 3.2974 11.084 4.0019C11.056 4.00158 11.028 3.99995 11 3.99995C7.13256 3.99995 4.00011 7.13254 4 11C4 14.8675 7.1325 18 11 18C14.8675 18 18 14.8675 18 11C18 10.9716 17.9974 10.9432 17.9971 10.915C18.7018 10.7971 19.3642 10.5566 19.9629 10.2158C19.9852 10.4742 20 10.7357 20 11C20 15.968 15.968 20 11 20C6.032 20 2 15.968 2 11C2.00011 6.03204 6.03206 1.99995 11 1.99995ZM16.5293 1.31929C16.7058 0.893246 17.2943 0.893246 17.4707 1.31929L17.7236 1.93061C18.1556 2.97343 18.9615 3.80614 19.9746 4.25679L20.6924 4.57612C21.1026 4.75903 21.1027 5.35623 20.6924 5.53901L19.9326 5.8769C18.9448 6.31622 18.1534 7.11927 17.7139 8.12788L17.4668 8.69331C17.2864 9.10744 16.7137 9.10744 16.5332 8.69331L16.2871 8.12788C15.8476 7.11924 15.0552 6.31623 14.0674 5.8769L13.3076 5.53901C12.8974 5.35624 12.8975 4.75902 13.3076 4.57612L14.0254 4.25679C15.0385 3.80614 15.8445 2.97346 16.2764 1.93061L16.5293 1.31929Z"
                            ></path>
                        </svg>
                    </template>
                </t-button>
            </t-tooltip>
        </t-aside>
        <t-content v-show="activateSceneConfigAside" style="width: 30%; height: 100%">
            <t-list style="width: 100%; height: 100%" size="small">
                <t-list-item
                    v-for="(attrs, tableName) in tableSearchMap"
                    :key="tableName"
                    style="width: 100%"
                >
                    <div style="width: 100%">
                        <h4 class="table-search-title">
                            <t-checkbox v-model="attrs.config.enabled" /><span
                                :style="{
                                    fontWeight: attrs.config.enabled ? 'bold' : 'normal',
                                }"
                                >{{ tableName }}</span
                            >
                        </h4>
                        <main v-if="attrs.config.enabled">
                            <t-input
                                style="width: 100%"
                                :value="attrs.config.search"
                                clearable
                                placeholder="搜索匹配字段值"
                                @change="(v: string) => doControlSearchChange(attrs.config, v)"
                            />
                            <t-space
                                align="center"
                                :size="2"
                                style="font-size: 12px; user-select: none !important"
                            >
                                <t-tag
                                    :key="1"
                                    @click="doControlExactMatch(attrs.config)"
                                    :checked="attrs.config.exact"
                                    size="small"
                                    style="margin-top: 4px; margin-right: 8px"
                                    :theme="attrs.config.exact ? 'success' : 'default'"
                                    >{{ attrs.config.exact ? '精确匹配' : '模糊匹配' }}

                                    <template #icon
                                        ><filter-3-icon
                                            :fill-color="'transparent'"
                                            :stroke-color="'currentColor'"
                                            :stroke-width="2"
                                        />
                                    </template>
                                </t-tag>
                                <t-tag
                                    v-for="field in attrs.list"
                                    :key="field.field"
                                    :title="field.field"
                                    :theme="
                                        attrs.config.fields.indexOf(field.field) != -1
                                            ? 'primary'
                                            : 'default'
                                    "
                                    @click="doControlFieldUseToMatch(attrs.config, field.field)"
                                    size="small"
                                    >{{ field.label }}</t-tag
                                >
                                <t-tooltip
                                    content="表配置的search属性子项，可用来修改显示搜索匹配字段"
                                >
                                    <help-circle-icon
                                        :fill-color="'transparent'"
                                        :stroke-color="'currentColor'"
                                        :stroke-width="2"
                                    />
                                </t-tooltip>
                            </t-space>
                        </main>
                    </div>
                </t-list-item>
            </t-list>
        </t-content>
    </t-layout>
    <div></div>
</template>

<script setup lang="ts">
import CodeEditor from '@/core/components/CodeEditor.vue'
import { type FilterRuleConfig, type RuntimeConfiguration } from '@/store/scene'
import { Filter3Icon, HelpCircleIcon } from 'tdesign-icons-vue-next'
import { computed } from 'vue'
import { parse } from 'yaml'

const configuration = defineModel<string>('configuration')
const runtimeConfiguration = defineModel<RuntimeConfiguration>('runtime-configuration')

const tableSearchMap = computed<TableSearchMap>(() => {
    if (configuration.value) {
        try {
            const result = parse(configuration.value)
            // 读取所有的 data 配置
            const mapList = ['conf', 'data', 'structure'].map((item) =>
                readTableSearchMap(result[item]),
            )

            return mergeTableSearchMapList(mapList)
            // eslint-disable-next-line @typescript-eslint/no-unused-vars
        } catch (ignored) {
            return {}
        }
    }
    return {}
})

const supportSceneRuntimeConfig = computed(() => {
    return Object.keys(tableSearchMap.value).length > 0
})

const activateSceneConfigAside = computed(() => {
    return runtimeConfiguration.value?.enabled && supportSceneRuntimeConfig.value
})

function doControlRuntimeConfEnable() {
    if (runtimeConfiguration.value) {
        runtimeConfiguration.value.enabled = !runtimeConfiguration.value.enabled
    } else {
        runtimeConfiguration.value = {
            enabled: true,
            rules: {},
        }
    }
}

// yaml列表项一般为 'xxx' 为  { 'xxx': T }格式
type YamlListItem<T> = string | Record<string, T>

type YamlSubConfig = Array<YamlListItem<{ search?: Array<YamlListItem<string>> }>>

function readYamlListItem<T>(item: YamlListItem<T>): { name: string; value: T | undefined } {
    if (typeof item === 'object') {
        const name = Object.keys(item)[0]!
        return {
            name,
            value: item[name],
        }
    }
    return {
        name: item as string,
        value: void 0,
    }
}

type TableSearchMap = Record<
    string,
    {
        config: FilterRuleConfig
        list: Record<'label' | 'field', string>[]
    }
>

function readTableSearchMap(obj: any): TableSearchMap {
    const map: TableSearchMap = {}
    if (!Array.isArray(obj)) {
        return map
    }
    const tableConfigList = obj as YamlSubConfig
    const tableNameSet = new Set<string>()

    for (const table of tableConfigList) {
        const { name: tableName, value: config } = readYamlListItem(table)
        tableNameSet.add(tableName)
        if (typeof config !== 'object') {
            continue
        }
        const searchList = config?.search
        if (!Array.isArray(searchList)) {
            continue
        }
        map[tableName] = {
            // 另外进行初始化
            config: doInitFilterRuleConfig(tableName),
            list: searchList.map((v) => {
                const item = readYamlListItem(v)

                return {
                    label: item.value || item.name,
                    field: item.name,
                }
            }),
        }
    }

    return map
}

function mergeTableSearchMapList(mapList: TableSearchMap[]): TableSearchMap {
    const tableNameSet = new Set<string>()
    const result: TableSearchMap = {}

    for (const map of mapList) {
        for (const tableName of Object.keys(map)) {
            tableNameSet.add(tableName)
            // 这里强制覆盖合并
            result[tableName] = map[tableName]!
        }
    }

    // 清除掉不存在的表
    if (runtimeConfiguration.value) {
        const allTableNameList = Object.keys(runtimeConfiguration.value.rules)
        for (const tableName of allTableNameList) {
            if (!tableNameSet.has(tableName)) {
                delete runtimeConfiguration.value.rules[tableName]
            }
        }
    }
    return result
}

function doInitFilterRuleConfig(tableName: string): FilterRuleConfig {
    if (!runtimeConfiguration.value) {
        runtimeConfiguration.value = {
            enabled: true,
            rules: {},
        }
    }
    if (!runtimeConfiguration.value.rules) {
        runtimeConfiguration.value.rules = {}
    }
    if (!runtimeConfiguration.value.rules[tableName]) {
        runtimeConfiguration.value.rules[tableName] = {}
    }
    if (!runtimeConfiguration.value.rules[tableName]['filter']) {
        runtimeConfiguration.value.rules[tableName]['filter'] = {
            fields: [],
            exact: false,
            param: '',
            search: '',
            enabled: false,
        }
    }
    return runtimeConfiguration.value.rules[tableName]['filter']!
}

function doUpdateExpr(filterRuleConfig: FilterRuleConfig) {
    const search = filterRuleConfig.search.replace(/'/g, "\\'")
    if (search.length == 0) {
        filterRuleConfig.param = ''
        return
    }
    filterRuleConfig.param = filterRuleConfig.fields
        .map((field) => {
            if (filterRuleConfig.exact) {
                return `T(String).valueOf(${field}) == '${search}'`
            } else {
                return `T(String).valueOf(${field}).contains('${search}')`
            }
        })
        .join(' or ')
}

function doControlFieldUseToMatch(filterRule: FilterRuleConfig, field: string) {
    const index = filterRule.fields.indexOf(field)
    if (index >= 0) {
        filterRule.fields.splice(index, 1)
    } else {
        filterRule.fields.push(field)
    }
    doUpdateExpr(filterRule)
}

function doControlExactMatch(filterRule: FilterRuleConfig) {
    filterRule.exact = !filterRule.exact
    doUpdateExpr(filterRule)
}

function doControlSearchChange(filterRule: FilterRuleConfig, search: string) {
    filterRule.search = search
    doUpdateExpr(filterRule)
}
</script>

<style scoped lang="scss">
.runtime-configuration-btn {
    position: absolute;
    top: 10px;
    right: 20px;
}
.table-search-title {
    > * {
        vertical-align: middle;
    }
}
</style>
