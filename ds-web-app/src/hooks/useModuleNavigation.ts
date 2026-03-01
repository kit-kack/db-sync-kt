import { ALL_GROUPS } from '@/pages/modules/all-groups'
import { useCallback } from 'react'
import { useNavigate } from 'react-router'

type AllGroupValues = (typeof ALL_GROUPS)[keyof typeof ALL_GROUPS]

export function useModuleNavigation() {
    const navigate = useNavigate()

    return {
        navigate,
        navigateToScene: useCallback((sceneId: string, group: AllGroupValues) => {
            navigate(`/s/${sceneId}/${group.path}`, {
                replace: true,
            })
        }, []),
    }
}
