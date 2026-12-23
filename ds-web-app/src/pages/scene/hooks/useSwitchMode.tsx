import { store } from '@/store'
import { $configurationChanged, $sceneId, $sceneMode, SceneMode } from '@/store/scene'
import { loadSceneForMode } from '@/utils/scene/scene-operate'
import { showConfirmModal } from '@/utils/showModal'
import { useAtom, useAtomValue } from 'jotai'
import { useState } from 'react'
import { notifications } from '@mantine/notifications'

export function useSwitchMode() {
    const [mode, setMode] = useAtom($sceneMode)
    const isChanged = useAtomValue($configurationChanged)
    const [loading, setLoading] = useState(false)

    async function switchMode(targetMode: SceneMode) {
        if (loading) return
        const currentMode = store.get($sceneMode)
        if (targetMode === currentMode) return
        const func = () => {
            setLoading(true)
            const notice = notifications.show({
                title: '正在切换界面模式',
                message: `正在准备${targetMode === SceneMode.CODE ? ' YAML 配置' : '配置工作台'}…`,
                autoClose: false,
                withCloseButton: false,
                loading: true,
            })
            loadSceneForMode(store.get($sceneId), targetMode)
                .then(() => {
                    setMode(targetMode)
                })
                .finally(() => {
                    notifications.hide(notice)
                    setLoading(false)
                })
        }
        if (isChanged) {
            showConfirmModal(() => ({
                title: '当前配置尚未保存，切换界面模式将会丢失变动',
                labels: { confirm: '丢弃变动，直接切换', cancel: '取消' },
                confirmProps: { color: 'red' },
                onConfirm() {
                    func()
                },
            })).catch(() => {
                // 取消/关闭确认弹窗时忽略 Promise 拒绝，保持在当前模式
            })
        } else {
            func()
        }
    }
    return { mode, loading, switchMode }
}
