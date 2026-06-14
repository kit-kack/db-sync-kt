import { store } from '@/store'
import { $sceneId, $sceneMode, SceneMode } from '@/store/scene'
import { loadSceneForMode } from '@/utils/scene/scene-operate'
import { useAtom } from 'jotai'
import { useState } from 'react'

export function useSwitchMode() {
    const [mode, setMode] = useAtom($sceneMode)
    const [loading, setLoading] = useState(false)

    function switchMode() {
        if (loading) return
        const newMode = mode === SceneMode.VISUAL ? SceneMode.CODE : SceneMode.VISUAL
        setLoading(true)
        loadSceneForMode(store.get($sceneId), newMode).then(() => {
            setMode(newMode)
            setLoading(false)
        })
    }
    return { mode, loading, switchMode }
}
