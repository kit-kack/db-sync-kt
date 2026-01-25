import axios from 'axios'
import { $visitMode } from '@/store/user'
import { store } from '@/store'
import { notifications } from '@mantine/notifications'

const TOKEN_KEY: string = 'token'

// 获取token
export function getTokenSync(): string | null {
    try {
        const token = localStorage.getItem(TOKEN_KEY)
        return token === 'null' ? null : token
    } catch {
        return null
    }
}

export function setToken(token: string) {
    localStorage.setItem(TOKEN_KEY, token)
}

/**
 * 后端接口地址
 */
export const APP_URL: string = (() => {
    if (!import.meta.env.DEV) {
        // 由于浏览器跨域限制，开发模式下不生效下面规则
        if (import.meta.env.MODE === 'development') {
            // 使用指定url(取vite环境变量)
            const appUrl = import.meta.env.VITE_APP_URL
            if (appUrl) {
                return appUrl
            }
        }

        // 前后端分离模式，从localStorage取url
        if (import.meta.env.MODE === 'isolate') {
            const appUrl = localStorage.getItem('appUrl')
            if (appUrl) {
                return appUrl
            }
        }
    }
    // utools环境场景
    // if (import.meta.env.MODE === 'utools') {
    // const appUrl = utools.dbStorage.getItem('appUrl')
    // if (appUrl) {
    // return appUrl
    // }
    // }

    // 前后端不分离模式：根据location取host
    const host = window.location.host
    return `http://${host}`
})()

const $axios = axios.create({
    baseURL: APP_URL,
})

$axios.interceptors.response.use(
    (res) => {
        // 获取session
        const visitMode = store.get($visitMode)
        const newVisitMode = res.headers['db-sync-visit']
        if (newVisitMode && newVisitMode !== visitMode) {
            store.set($visitMode, newVisitMode)
        }
        // 错误提示
        if (res.status >= 400) {
            const message = res.data?.message || res.data || res.statusText
            notifications.show({
                title: '请求失败',
                message: `${message}`,
            })
            console.error('error', res, message)
            throw new Error(message)
        }

        return res
    },
    (error) => {
        const message = error.response?.data || error.message
        notifications.show({
            title: '请求失败',
            message: `${message}`,
        })
        console.error('error', error, message)
        throw new Error(message)
    },
)

export { $axios }
