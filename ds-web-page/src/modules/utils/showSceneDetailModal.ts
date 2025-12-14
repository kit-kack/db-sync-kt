import type { SceneInstance } from '@/store/scene'
import SceneDetailModal from '@/modules/components/SceneDetailModal.vue'
import { h } from 'vue'
import { showModal } from '@/utils/showModal'

export function showSceneDetailModal(scene?: SceneInstance) {
    showModal((options) => {
        return {
            width: '40vw',
            header: false,
            closeBtn: false,
            body: () => h(SceneDetailModal, { ...options, instance: scene }),
        }
    })
}
