import { Code, Container, Paper, Typography, Text, Button } from '@mantine/core'

export function SyncReadMe() {
    return (
        <div>
            你可以进行<span className="font-bold px-2">保存方案</span>
            来将当前场景的数据库YAML配置保存共享。
            <br />
            后续新增场景选择
            <span className="font-bold  px-2">通用同步</span>
            模块时, 可选择此方案来快速复用相同YAML配置
        </div>
    )
}
