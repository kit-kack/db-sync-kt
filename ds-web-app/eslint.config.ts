import antfu from '@antfu/eslint-config'

export default antfu({
    stylistic: {
        indent: 4,
        quotes: 'double',
        semi: true,
    },
    markdown: true,
    jsonc: true,
    test: true,
    typescript: true,
    yaml: true,
    react: true,
    formatters: {
        markdown: 'prettier',
    },
})
