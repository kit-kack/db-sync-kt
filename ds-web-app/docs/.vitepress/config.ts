import { defineConfig } from 'vitepress'

export default defineConfig({
    outDir: '../dist/docs',
    cacheDir: '../.vitepress-cache',
    title: 'db-sync-kt',
    description: '数据库增量脚本生成工具',
    lang: 'zh-CN',
    base: '/docs/',
    head: [['link', { rel: 'icon', href: '/db.svg' }]],
    themeConfig: {
        nav: [
            { text: '首页', link: '/' },
            { text: '配置', link: '/guide/getting-started' },
            { text: '代码', link: '/code/getting-started' },
        ],
        sidebar: {
            '/code/': [
                {
                    text: '核心',
                    items: [
                        { text: '快速开始', link: '/code/getting-started' },
                        { text: 'SqlTemplate', link: '/code/sql-template' },
                        {
                            text: 'AdvancedAction',
                            items: [
                                { text: '数据与结构同步', link: '/code/advanced-action/sync' },
                                { text: '手动生成', link: '/code/advanced-action/manual' },
                                {
                                    text: 'Kotlin 脚本',
                                    link: '/code/advanced-action/kotlin-script',
                                },
                            ],
                        },
                        { text: 'DataLoader', link: '/code/advanced-action/data-loader' },
                        { text: '拦截器', link: '/code/interceptor' },
                    ],
                },
                {
                    text: '字典生成',
                    items: [
                        { text: 'FETCH_DATA - 拉取字典数据', link: '/code/dict/fetch-data' },
                        { text: 'GEN_SQL - 生成字典SQL', link: '/code/dict/gen-sql' },
                    ],
                },
            ],
            '/guide/': [
                {
                    text: '指南',
                    items: [
                        { text: '快速开始', link: '/guide/getting-started' },
                        { text: '默认 type-mapping 映射', link: '/guide/type-mapping' },
                        {
                            text: '规则',
                            items: [
                                { text: 'PrimaryKeysRule', link: '/guide/rules/primary-keys-rule' },
                                { text: 'PassRule', link: '/guide/rules/pass-rule' },
                                { text: 'FilterRule', link: '/guide/rules/filter-rule' },
                                { text: 'IgnoreRule', link: '/guide/rules/ignore-rule' },
                                { text: 'GenerateRule', link: '/guide/rules/generate-rule' },
                                { text: 'UpdateRule', link: '/guide/rules/update-rule' },
                                { text: 'GroupRule', link: '/guide/rules/group-rule' },
                                { text: 'RelationRule', link: '/guide/rules/relation-rule' },
                            ],
                        },
                    ],
                },
            ],
        },
    },
})
