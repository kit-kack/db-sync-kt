import { store } from '@/store'
import { $configurationChanged, $sceneId, $sceneMode, SceneMode } from '@/store/scene'
import { loadSceneForMode } from '@/utils/scene/scene-operate'
import { showConfirmModal } from '@/utils/showModal'
import { useAtom, useAtomValue } from 'jotai'
import { useState } from 'react'

export function useSwitchMode() {
  const [mode, setMode] = useAtom($sceneMode)
  const isChanged = useAtomValue($configurationChanged)
    const [loading, setLoading] = useState(false)

    async function switchMode() {
      if (loading) return
      const func = () => {
        const newMode = mode === SceneMode.VISUAL ? SceneMode.CODE : SceneMode.VISUAL
        setLoading(true)
        loadSceneForMode(store.get($sceneId), newMode).then(() => {
            setMode(newMode)
            setLoading(false)
        })
      }
      if (isChanged) {
        showConfirmModal(() => ({
          title: '当前模式下配置未保存，切换模式将会丢失配置',
          labels: { 'confirm': '丢弃变动，直接切换', 'cancel': '取消' },
          confirmProps: { color: 'red'},
          onConfirm() {
            func()
          },
        }))
      } else {
        func()
      }
    }
    return { mode, loading, switchMode }
}
