import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { resolve } from 'path'
import tsconfigPaths from 'vite-tsconfig-paths'
import svgr from 'vite-plugin-svgr'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
    const env = loadEnv(mode, process.cwd())
    return {
        plugins: [tailwindcss(), react(), svgr(), tsconfigPaths()],
        resolve: {
            alias: {
                '@': resolve(__dirname, './src'),
                '@assets': resolve(__dirname, './src/assets'),
                '@components': resolve(__dirname, './src/components'),
                '@utils': resolve(__dirname, './src/utils'),
                '@hooks': resolve(__dirname, './src/hooks'),
                '@store': resolve(__dirname, './src/store'),
                '@api': resolve(__dirname, './src/api'),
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