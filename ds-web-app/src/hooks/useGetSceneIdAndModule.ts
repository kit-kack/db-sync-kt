import { ALL_GROUPS } from '@/pages/modules/all-groups'
import type { LookupGroup } from '@/pages/modules/type'
import { router } from '@/routes'
import { useMemo } from 'react'
import { useLocation } from 'react-router'

function resovlePath(pathname: string) {
    // 解析路径
    if (pathname.startsWith('/s/') || pathname.startsWith('s/')) {
        const arr = pathname.split('/')

        const path = arr[3]

        for (const [domain, instance] of Object.entries(ALL_GROUPS)) {
            if (path === instance.path) {
                return {
                    sceneId: arr[2],
                    domainInstance: instance,
                    domain: domain,
                }
            }
        }
        return { sceneId: arr[2], domain: null, domainInstance: null }
    }
    return { sceneId: null, domain: null, domainInstance: null }
}

export function useGetSceneIdAndModule(): {
    sceneId: string | null
    domain: string | null
    domainInstance: LookupGroup<any> | null
} {
    const location = useLocation()
    //  if (location.pathname.startsWith('/s/')) {
    //         if (nowScene.moduleList) {
    //             const index = location.pathname.lastIndexOf('/')
    //             const nowSubRoute = location.pathname.substring(index + 1)
    //             for (const module of nowScene.moduleList) {
    //                 // @ts-ignore
    //                 const group = ALL_GROUPS[module.domain] as LookupGroup<string>
    //                 if (group && group.route === nowSubRoute) {
    //                     return module.name
    //                 }
    //             }
    //         }
    //         return '数据库同步工具'
    //     }
    const result = useMemo(() => {
        // 解析路径
        const pathname = location.pathname
        return resovlePath(pathname)
    }, [location.pathname])

    return result
}

export function getCurrentSceneIdAndModule() {
    const path = router.state.location.pathname
    return resovlePath(path)
}
