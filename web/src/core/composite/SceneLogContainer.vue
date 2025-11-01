<template>
    <div
        class="log-container"
        ref="log-container"
        v-if="$scene.status !== null"
        @mouseout="nowHoverLogGroup = ''"
    >
        <span
            v-for="(item, index) in logList"
            :key="item.message + '_' + item.group + '_' + index"
            :class="[
                'log-item',
                item.event?.source,
                item.group === nowHoverLogGroup ? 'active' : '',
            ]"
            @mouseenter="nowHoverLogGroup = item.group"
        >
            {{ item.message }} <br />
        </span>
    </div>

    <div class="flex-center" style="height: 100%" v-else-if="$scene.runningSessionKey.type != null">
        <t-empty
            :title="
                $scene.runningSessionKey.type === 'self'
                    ? '当前场景运行操作来自于当前会话，你可进行下面操作'
                    : '监测到有进行中的场景执行，是否同步查看日志输出'
            "
        >
            <template #image>
                <system-regulation-icon
                    :fill-color="'transparent'"
                    :stroke-color="'currentColor'"
                    :stroke-width="2"
                />
            </template>
            <template #action>
                <t-space>
                    <t-button @click="$emit('start')">同步查看</t-button>
                    <t-button theme="danger" @click="$emit('stop')">终止</t-button>
                </t-space>
            </template>
        </t-empty>
    </div>

    <div v-else class="flex-center" style="height: 100%">
        <t-empty title="这个世界貌似很安静唉，不如试试下面的按钮，热闹起来！">
            <template #image>
                <unhappy-icon
                    :fill-color="'transparent'"
                    :stroke-color="'currentColor'"
                    :stroke-width="2"
                />
            </template>
            <template #action>
                <t-button @click="$emit('start')">启动</t-button>
            </template>
        </t-empty>
    </div>
</template>

<script setup lang="ts">
import { ref, toValue, useTemplateRef } from 'vue'
import { type DbEventLog } from '@/store/event'
import { $scene } from '@/store/scene'
import { SystemRegulationIcon, UnhappyIcon } from 'tdesign-icons-vue-next'

const nowHoverLogGroup = ref<string>('')

defineProps<{
    logList: DbEventLog[]
}>()

defineEmits<{
    (e: 'start'): void
    (e: 'stop'): void
}>()

const logContainerRef = useTemplateRef<HTMLDivElement>('log-container')
function scrollToBottom() {
    // log-container滚动到最下面
    const finalRef = toValue(logContainerRef)!!
    if (finalRef) {
        finalRef.scrollTop = finalRef.scrollHeight
    }
}
defineExpose({
    scrollToBottom,
})
</script>

<style scoped lang="scss">
.log-container {
    background: #1e1f22;
    color: #aaa;
    overflow: auto;
    height: 100%;
    width: 100%;
    padding: 10px;
    margin-bottom: 10px;
    .log-item {
        border-bottom: 1px solid transparent;
        transition: all 0.3s;
        text-wrap: nowrap;
        &.active {
            border-bottom-color: #777;
            background-color: rgba(255, 255, 255, 0.1);
        }

        &.sql-gen {
            color: seagreen;
        }

        &.error {
            color: indianred;
        }
    }
}
</style>
