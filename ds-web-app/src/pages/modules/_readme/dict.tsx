import { Container, Divider, Group, Text, Badge } from '@mantine/core'
import { ALL_GROUPS } from '../all-groups'
import { useAtomValue } from 'jotai'
import { $theme } from '@/store/ui'
import { Editor } from '@monaco-editor/react'

const FETCH_DATA_SQL_EXAMPLE = `\
-- 以下为SQL代码示例
select g.clsno as gcode, -- gcode: 字典组编码
       g.clsname as gname, -- gname: 字典组名称
       d.itemcode as code, -- code: 码值
       d.cnname as text,  -- text: 文本
       d.orderno as sort, -- sort: 排序
       null as id         -- id: 码值id(可选)
from [[tm_sttc_datalist]] g  -- 相关表需要使用[[...]]包裹
left join [[tm_sttc_datadict]] d on d.clsno = g.clsno
WHERE d.itemcode is not null or d.cnname is not null\
`

const GEN_SQL_EXAMPLE = `\
// 以下为Kotlin代码示例
val data = context.attrs["data"] as Map<String, Any?>
val groupCode = data["code"] as String // code: 字典组编码
val groupName = data["name"] as String // name: 字典组名称
val dictList = data["children"] as List<Map<String, Any?>>  // 码值列表 { code: 码值, text: 文本, sort: 排序, id: 码值id(可选) }[]
// 后续自定义处理上述参数来生成相关SQL...\
`

export function DictReadMe() {
    const theme = useAtomValue($theme)
    const lookups = ALL_GROUPS.DICT_GEN.lookups
    return (
        <Container>
            <Divider
                my="xs"
                label={
                    <Group>
                        <Text size="sm">
                            {lookups.FETCH_DATA.lookup} - {lookups.FETCH_DATA.desc}
                        </Text>
                        <Badge>{lookups.FETCH_DATA.language}</Badge>
                    </Group>
                }
                labelPosition="left"
            />
            提供SQL去查询字典缓存, 用于页面快速选择和匹配
            <Editor
                options={{ readOnly: true }}
                theme={theme === 'dark' ? 'vs-dark' : 'light'}
                value={FETCH_DATA_SQL_EXAMPLE}
                language={lookups.FETCH_DATA.language}
                height={FETCH_DATA_SQL_EXAMPLE.split('\n').length * 20 + 'px'}
                width="100%"
            />
            <Divider
                my="xs"
                className="mt-4"
                label={
                    <Group>
                        <Text size="sm">
                            {lookups.GEN_SQL.lookup} - {lookups.GEN_SQL.desc}
                        </Text>
                        <Badge>{lookups.GEN_SQL.language}</Badge>
                    </Group>
                }
                labelPosition="left"
            />
            使用kotlin代码去自定义实现生成字典SQL逻辑
            <Editor
                options={{ readOnly: true }}
                theme={theme === 'dark' ? 'vs-dark' : 'light'}
                value={GEN_SQL_EXAMPLE}
                language={lookups.GEN_SQL.language}
                height={GEN_SQL_EXAMPLE.split('\n').length * 20 + 'px'}
                width="100%"
            />
        </Container>
    )
}
