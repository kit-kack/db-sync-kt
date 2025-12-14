import type { SceneInstance } from '@/store/scene'
import { DialogPlugin } from 'tdesign-vue-next'
import SceneDetailModal from '@/modules/components/SceneDetailModal.vue'
import { h } from 'vue'

export function showSceneDetailModal(scene?: SceneInstance) {
    let confirmCallback: (() => Promise<void>) | null = null

    function onConfirm(callback: () => Promise<void>) {
        confirmCallback = callback
    }

    const instance = DialogPlugin.confirm({
        width: '40vw',
        header: false,
        closeBtn: false,
        confirmBtn: '保存',
        onConfirm: async () => {
            if (confirmCallback) {
                await confirmCallback()
            }
            instance.destroy()
        },
        body: () => h(SceneDetailModal, { onConfirm, instance: scene }),
    })
}
