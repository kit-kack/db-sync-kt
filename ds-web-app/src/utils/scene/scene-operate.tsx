import { sceneApis, type SceneVersion } from '@/api/scene'
import { store } from '@/store'
import {
    $canEditScene,
    $devDatabase,
    $loadedSceneId,
    $nowConfiguration,
    $nowDebouncedConfiguration,
    $nowRuntimeConf,
    $nowScene,
    $originConfiguration,
    $originRuntimeConf,
    $sceneId,
    $sceneMode,
    $testDatabase,
    type Database,
    SceneMode,
} from '@/store/scene'
import type { LoaderFunctionArgs } from 'react-router'
import type { SceneConfiguration } from './configuration-def'
import { parseJdbcUrl } from './parseJdbcUrl'
import { getStoredUiSetting } from '@/store/ui'
import { notifications } from '@mantine/notifications'

/**
 * 加载场景
 */
export async function loadScene(sceneId: string) {
    const uiSetting = getStoredUiSetting()
    const sceneMode =
        uiSetting.preferSceneMode === SceneMode.CODE ? SceneMode.CODE : SceneMode.WORKBENCH
    await loadSceneForMode(sceneId, sceneMode)
}

export async function loadSceneForMode(sceneId: string, mode: SceneMode) {
    // 兼容历史调用：已移除的 visual 模式统一回落到配置工作台
    const resolvedMode = mode === SceneMode.CODE ? SceneMode.CODE : SceneMode.WORKBENCH
    if (resolvedMode !== SceneMode.CODE) {
        const [scene, configuration, testDatabase, devDatabase] = await Promise.all([
            await sceneApis.details(sceneId),
            await sceneApis.loadConf<SceneConfiguration>(sceneId, 'main'),
            await sceneApis.loadConf<Database>(sceneId, 'test'),
            await sceneApis.loadConf<Database>(sceneId, 'dev'),
        ])
        store.set($sceneMode, resolvedMode)
        store.set($nowScene, scene)
        store.set($originConfiguration, scene.configuration)
        store.set($nowConfiguration, scene.configuration)
        store.set($nowRuntimeConf, structuredClone(configuration))
        store.set($originRuntimeConf, configuration)
        store.set($testDatabase, resolveDatabase(testDatabase))
        store.set($devDatabase, resolveDatabase(devDatabase))
    } else {
        const scene = await sceneApis.details(sceneId)
        store.set($sceneMode, resolvedMode)
        store.set($nowScene, scene)
        store.set($originConfiguration, scene.configuration)
        store.set($nowDebouncedConfiguration, scene.configuration, { immediate: true })
    }
}

/**
 * 合并 JDBC URL 解析结果，并保持与 YAML 模式解析配置时一致的数据库名展示规则。
 * Oracle 的数据库名取连接用户名（YAML 模式下同样用 username 作为 catalog）。
 */
function resolveDatabase(database: Database): Database {
    const resolved: Database = { ...database, ...parseJdbcUrl(database) }
    if (resolved.dialect === 'oracle' || resolved.dialect === 'oceanbase_oracle') {
        resolved.catalog = resolved.username
    }
    return resolved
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
export function resetRuntimeConf() {
    if (store.get($sceneMode) !== SceneMode.CODE) {
        store.set($nowRuntimeConf, structuredClone(store.get($originRuntimeConf)))
    } else {
        store.set($nowConfiguration, store.get($originConfiguration))
    }
}

/**
 * 将历史版本快照覆盖到本地编辑状态，不保存到服务端
 */
export function applySceneVersionToLocal(version: SceneVersion) {
    if (store.get($sceneMode) !== SceneMode.CODE) {
        if (version.confMain) {
            store.set($nowRuntimeConf, structuredClone(version.confMain))
        }
        if (version.confTest) {
            store.set($testDatabase, resolveDatabase(version.confTest as Database))
        }
        if (version.confDev) {
            store.set($devDatabase, resolveDatabase(version.confDev as Database))
        }
        return
    }
    store.set($nowConfiguration, version.configuration ?? '')
}

/**
 * 保存配置
 */
export function saveRuntimeConf() {
    // 每个场景单独控制编辑保存权限，只读用户不允许保存
    if (!store.get($canEditScene)) {
        notifications.show({
            title: '保存失败',
            message: '无编辑保存权限，请联系管理员开通该场景的编辑权限',
            color: 'red',
        })
        return
    }
    if (store.get($sceneMode) !== SceneMode.CODE) {
        const configuration = store.get($nowRuntimeConf)
        sceneApis.saveConf(store.get($sceneId), 'main', configuration).then(() => {
            store.set($originRuntimeConf, structuredClone(configuration))
        })
    } else {
        const configuration = store.get($nowConfiguration)
        sceneApis.saveScene({ id: store.get($sceneId), configuration }).then(() => {
            store.set($originConfiguration, structuredClone(configuration))
        })
    }
}
