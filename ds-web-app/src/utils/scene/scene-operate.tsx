import { sceneApis } from '@/api/scene'
import { store } from '@/store'
import {
    $configurationChanged,
    $debouncedRuntimeConf,
    $initScene,
    $loadedSceneId,
    $nowConfiguration,
    $nowDebouncedConfiguration,
    $nowScene,
    $sceneId,
} from '@/store/scene'
import { modals } from '@mantine/modals'
import type { LoaderFunctionArgs } from 'react-router'

/**
 * 加载场景
 */
export async function loadScene(sceneId: string) {
    const scene = await sceneApis.details(sceneId)
    store.set($initScene, structuredClone(scene))
    store.set($nowScene, scene)
    store.set($nowDebouncedConfiguration, scene.configuration, { immediate: true })
    return scene
}

export async function readSceneInClientLoader(loader: LoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    // is need to load scene
    if (store.get($loadedSceneId) !== sceneId) {
        await loadScene(sceneId)
    }
    return { scene: store.get($nowScene) }
}

/**
 * 还原配置
 */
export function resetConfiguration() {
    store.set($nowDebouncedConfiguration, store.get($initScene).configuration)
}

/**
 * 保存配置
 */
export function saveConfiguration() {
    const saveAction = () => {
        const configuration = store.get($nowConfiguration)

        sceneApis
            .saveScene({
                id: store.get($sceneId),
                configuration: configuration,
            })
            .then((res) => {
                // 保存成功
                store.set($initScene, {
                    ...store.get($initScene),
                    configuration: configuration,
                })
            })
    }

    // 判断是否存在密码配置
    const runtimeConf = store.get($debouncedRuntimeConf)
    const devPassword =
        runtimeConf?.dataSource?.dev?.password || runtimeConf?.dataSource?.base?.password
    const testPassword =
        runtimeConf?.dataSource?.test?.password || runtimeConf?.dataSource?.base?.password
    const hasPassword = devPassword != null || testPassword != null
    if (hasPassword) {
        modals.openConfirmModal({
            title: '密码操作',
            children: (
                <>
                    配置中存在本地密码信息，保存前请进行下面操作
                    {devPassword && <div>dev密码: {devPassword}</div>}
                    {testPassword && <div>test密码: {testPassword}</div>}
                </>
            ),
            labels: { confirm: '覆盖远程密码', cancel: '丢弃本地密码' },
            onCancel: () => {
                store.set($debouncedRuntimeConf, (draft) => {
                    if (draft.dataSource?.dev?.password) delete draft.dataSource.dev.password
                    if (draft.dataSource?.test?.password) delete draft.dataSource.test.password
                    if (draft.dataSource?.base?.password) delete draft.dataSource.base.password
                })
                if (store.get($configurationChanged)) {
                    saveAction()
                }
            },
            onConfirm: async () => {
                if (devPassword) {
                    await sceneApis.changeScenePwd({
                        sceneId: store.get($sceneId),
                        env: 'DEV',
                        pwd: devPassword,
                    })
                }
                if (testPassword) {
                    await sceneApis.changeScenePwd({
                        sceneId: store.get($sceneId),
                        env: 'TEST',
                        pwd: testPassword,
                    })
                }
                store.set($debouncedRuntimeConf, (draft) => {
                    if (draft.dataSource?.dev?.password) delete draft.dataSource.dev.password
                    if (draft.dataSource?.test?.password) delete draft.dataSource.test.password
                    if (draft.dataSource?.base?.password) delete draft.dataSource.base.password
                })
                if (store.get($configurationChanged)) {
                    saveAction()
                }
            },
            onClose: () => {},
        })
    } else {
        saveAction()
    }
}
