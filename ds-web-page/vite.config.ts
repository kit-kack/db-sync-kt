import { fileURLToPath, URL } from 'node:url'

import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueJsx from '@vitejs/plugin-vue-jsx'
import vueDevTools from 'vite-plugin-vue-devtools'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { TDesignResolver } from '@tdesign-vue-next/auto-import-resolver'
import { visualizer } from 'rollup-plugin-visualizer'
import tailwindcss from '@tailwindcss/vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
    const env = loadEnv(mode, process.cwd())
    return {
        plugins: [
            tailwindcss(),
            vue(),
            vueJsx(),
            vueDevTools(),
            AutoImport({
                resolvers: [
                    TDesignResolver({
                        library: 'vue-next',
                    }),
                ],
            }),
            Components({
                resolvers: [
                    TDesignResolver({
                        library: 'vue-next',
                    }),
                ],
            }),
            visualizer({
                gzipSize: true,
                brotliSize: true,
                emitFile: false,
                filename: 'visualizer.html', //分析图生成的文件名
                open: true, //如果存在本地服务端口，将在打包后自动展示
            }),
        ],
        resolve: {
            alias: {
                '@': fileURLToPath(new URL('./src', import.meta.url)),
            },
        },
        server: {
            proxy: {
                '/api': {
                    target: env.VITE_APP_URL,
                },
                [env.VITE_ADMIN_URL]: {
                    target: env.VITE_APP_URL,
                },
                '/db-sync': {
                    target: env.VITE_APP_URL,
                },
            },
        },
        build: {
            rollupOptions: {
                output: {
                    manualChunks: (e) => {
                        if (e.includes('/node_modules/monaco-editor/')) {
                            return 'monaco'
                        }
                        return 'vendor'
                    },
                },
            },
        },
    }
})
