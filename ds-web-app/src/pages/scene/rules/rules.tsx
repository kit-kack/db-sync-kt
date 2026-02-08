import { Text } from '@mantine/core'

export interface RuleDoc {
    name: string
    description: React.ReactNode
    alias: string[]
    code: string
}

export const docList: RuleDoc[] = [
    {
        name: 'PrimaryKeysRule',
        description: (
            <Text size="sm">
                本工具主要根据表主键来定位开发和测试环境中的同一笔数据，从而进行后续的差异数据对比。
                <br />
                由于一些表并不存在主键，这里需要我们手动去配置主键
            </Text>
        ),
        alias: ['keys', 'primaryKeys'],
        code: `\
rules:
    - keys: id,name   # 表示id和name字段为表主键
    - keys: <ALL>     # 表示所有字段都为表主键
    - keys: !id,!name # 表示除了id和name之外所有的键作为表主键
`,
    },
    {
        name: 'PassRule',
        description: <Text size="sm">若差异变动数据满足忽略条件，后续将不会生成出现在脚本中</Text>,
        alias: ['pass'],
        code: `\
rules:
 - pass: one == 123123   # 使用SpEl表达式
`,
    },
    {
        name: 'IgnoreRule',
        description: (
            <Text size="sm">
                对比数据时忽略比较一些字段，但其他字段存在差异时这些字段也会相应覆盖生成。 <br />
                另外该规则继承全局的diff-ignore-columns属性
            </Text>
        ),
        alias: ['ignore'],
        code: `\
rules:
 - ignore: one,two   # 忽略one和two字段, 语法规则参考PrimaryKeysRule
`,
    },
    {
        name: 'GenerateRule',
        description: <Text size="sm">覆盖全局配置，单独设置某张表的数据生成模式</Text>,
        alias: ['gen', 'generate'],
        code: `\
rules:
 - gen: <FULL> #全量生成
 - gen: <DIFF> #增量生成
`,
    },
    {
        name: 'GroupRule',
        description: <Text size="sm">若某组下任一数据变动，该组下所有数据将会全量生成</Text>,
        alias: ['group', 'groupBy'],
        code: `\
rules:
  - group: id,name #指定id 和 name 分组,语法规则参考PrimaryKeysRule
`,
    },
    {
        name: 'RelationRule',
        description: (
            <Text size="sm">
                指定两张表之间的关联关系
                <br />
                注意点： 字段关联只能是单向的，不能双向关联
                <br />
                正常情况下效果等同于GroupRule,但本规则支持树型结构优化输出，且可为FilterRule提供辅助分析
            </Text>
        ),
        alias: ['ref', 'relation'],
        code: `\
rules:
    # A表字段a1 关联了 B表字段b1 （B表字段b1为父表字段）
  - ref: a.a1 -> b.b1
    # 如果是在A表下配置该规则: B表字段b1 关联了 A表字段a1 （A表字段a1为父表字段）（$会自动解析为当前配置所在表名）
  - ref: $.a1 <- b.b1
    # 可以多个字段关联
  - ref: a.a1 -> b.b1 && a.a2 -> b.b2 && a.a3 = 'xxx'
    # 支持树形结构表关联自身
  - ref: $.parent_id -> $.id
`,
    },
    {
        name: 'FilterRule',
        description: (
            <Text size="sm">
                使用SpEl表达式对输出结果进行收集（注意不同于PassRule）,
                <br />
                借助RelationRule可收集关联表变动数据，最终将筛选结果追加到生成文件的最后区分出来
                <br />
            </Text>
        ),
        alias: ['where', 'filter', 'filtered', 'filterBy', 'on'],
        code: `\
table_xxx:
  rules:
    - filter: one == 123123   # 使用SpEl表达式来筛选输出结果
`,
    },
]
