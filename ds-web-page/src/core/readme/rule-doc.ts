export interface RuleDoc {
    name: string
    description: string
    alias: string[]
    code: string
}

export const docList: RuleDoc[] = [
    {
        name: 'PrimaryKeysRule',
        description:
            '本工具主要根据表主键来定位开发和测试环境中的同一笔数据，从而进行后续的差异数据对比。<br />由于一些表并不存在主键，这里需要我们手动去配置主键',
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
        description: '若差异变动数据满足忽略条件，后续将不会生成出现在脚本中',
        alias: ['pass'],
        code: `\
rules:
 - pass: one == 123123   # 使用SpEl表达式
`,
    },
    {
        name: 'IgnoreRule',
        description:
            '对比数据时忽略比较一些字段，后续相关字段可能不生成在脚本中(update-statement: diff情况下不会生成在update语句中)。 <br />另外该规则继承全局的diff-ignore-columns属性',
        alias: ['ignore'],
        code: `\
rules:
 - ignore: one,two   # 忽略one和two字段, 语法规则参考PrimaryKeysRule
`,
    },
    {
        name: 'GenerateRule',
        description: '覆盖全局配置，单独设置某张表的数据生成模式',
        alias: ['gen', 'generate'],
        code: `\
rules:
 - gen: <FULL> #全量生成
 - gen: <DIFF> #增量生成
`,
    },
    {
        name: 'GroupRule',
        description: '若某组下任一数据变动，该组下所有数据将会全量生成',
        alias: ['group', 'groupBy'],
        code: `\
rules:
  - group: id,name #指定id 和 name 分组,语法规则参考PrimaryKeysRule
`,
    },
    {
        name: 'RelationRule',
        description:
            '指定两张表之间的关联关系<br/>注意点：<br/> 1. 目前不支持关联自身表<br/>  2. 字段关联只能是单向的，不能双向关联<br/>正常情况下效果等同于GroupRule,但本规则可为FilterRule提供辅助分析',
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
        description:
            '使用SpEl表达式对输出结果进行收集（注意不同于PassRule),<br/>借助RelationRule可收集关联表变动数据，最终将筛选结果追加到生成文件的最后区分出来<br/>',
        alias: ['where', 'filter', 'filtered', 'filterBy', 'on'],
        code: `\
table_xxx:
  search:  # 该配置可选，用于可视化查询时模糊/精确匹配的字段（配置该项后编辑器右上角有相应搜索按钮）,最终会生成一条FilterRule
    - id
    - name: 文本  # 为字段添加中文注释
  rules:
    - filter: one == 123123   # 使用SpEl表达式来筛选输出结果
`,
    },
]
