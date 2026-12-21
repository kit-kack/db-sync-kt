import { defineConfig } from 'vitepress'
import { copyFileSync, mkdirSync, readdirSync } from 'node:fs'
import { dirname, join } from 'node:path'

/**
 * 将文档源 Markdown 一并复制到 VitePress 构建产物目录，
 * 供后端从 classpath 的 static/docs 读取 Markdown 页面。
 */
function copyMarkdownFiles(srcDir: string, outDir: string) {
    for (const entry of readdirSync(srcDir, { withFileTypes: true })) {
        if (entry.name === '.vitepress' || entry.name === 'node_modules' || entry.name === 'dist') {
            continue
        }
        const srcPath = join(srcDir, entry.name)
        const outPath = join(outDir, entry.name)
        if (entry.isDirectory()) {
            copyMarkdownFiles(srcPath, outPath)
        } else if (entry.isFile() && entry.name.endsWith('.md')) {
            mkdirSync(dirname(outPath), { recursive: true })
            copyFileSync(srcPath, outPath)
        }
    }
}

export default defineConfig({
    outDir: '../dist/docs',
    cacheDir: '../.vitepress-cache',
    buildEnd(siteConfig) {
        copyMarkdownFiles(siteConfig.srcDir, siteConfig.outDir)
    },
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
