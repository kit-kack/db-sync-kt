import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { resolve } from 'path'
import svgr from 'vite-plugin-svgr'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
    const env = loadEnv(mode, process.cwd())
    return {
        plugins: [
            tailwindcss(),
            react({
                babel: {
                    plugins: [['babel-plugin-react-compiler', { target: '19' }]],
                },
            }),
            svgr(),
        ],
        resolve: {
            tsconfigPaths: true,
            alias: {
                '@': resolve(import.meta.dirname, './src'),
                '@assets': resolve(import.meta.dirname, './src/assets'),
                '@components': resolve(import.meta.dirname, './src/components'),
                '@utils': resolve(import.meta.dirname, './src/utils'),
                '@hooks': resolve(import.meta.dirname, './src/hooks'),
                '@store': resolve(import.meta.dirname, './src/store'),
                '@api': resolve(import.meta.dirname, './src/api'),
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
            rolldownOptions: {
                output: {
                    codeSplitting: {
                        groups: [
                            {
                                name: 'monaco',
                                test: /node_modules[\\/](?:\.pnpm[\\/][^\\/]+[\\/]node_modules[\\/])?(?:monaco-editor|@monaco-editor[\\/](?:react|loader)|state-local)[\\/]/,
                                priority: 30,
                            },
                            {
                                name: 'mantine',
                                test: /node_modules[\\/](@mantine|mantine-datatable)[\\/]/,
                                priority: 20,
                            },
                            {
                                name: 'react',
                                test: /node_modules[\\/](react|react-dom|react-router|scheduler|@remix-run)[\\/]/,
                                priority: 10,
                            },
                            {
                                name: 'vendor',
                                test: /node_modules[\\/]/,
                                priority: 1,
                            },
                        ],
                    },
                },
            },
        },
    }
})
