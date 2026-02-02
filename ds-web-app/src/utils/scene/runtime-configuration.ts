import { notifications } from '@mantine/notifications'
import { parse, stringify } from 'yaml'
import type { SceneConfiguration } from './configuration-def'

export function parseConfiguration(configuration: string): SceneConfiguration | undefined {
    try {
        // const config = parse(configuration, {
        //     keepSourceTokens: true,
        // })

        // console.log('config', config, (config.getIn(['dataSource', 'dev']) as YAMLMap).toJSON())
        // const str = stringify(config)
        // console.log('str', str == configuration.trim(), str)
        return parse(configuration, {
            keepSourceTokens: true,
        })
    } catch (e) {
        console.error(e)
        notifications.show({
            title: '解析配置文件失败',
            message: '请检查配置文件是否正确',
            color: 'red',
        })
        return void 0
    }
}

export function stringifyConfiguration(configuration: SceneConfiguration | undefined): string {
    return stringify(configuration || {})
}
