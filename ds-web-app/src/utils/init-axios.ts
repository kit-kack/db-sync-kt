import axios from 'axios'
import { notifications } from '@mantine/notifications'
import { isEmpty } from 'lodash-es'
import { removeCookie } from 'tiny-cookie'
import { router } from '@/routes'

export const TOKEN_KEY: string = 'db-sync-token'

// 获取token
export function getTokenSync(): string | null {
    try {
        // 这里热加载存在问题，必须使用字面量
        const token = localStorage.getItem('db-sync-token')
        return isEmpty(token) ? null : token
    } catch (error) {
        return null
    }
}

export function setToken(token: string) {
    localStorage.setItem(TOKEN_KEY, token)
}

export function removeToken() {
    localStorage.removeItem(TOKEN_KEY)
    removeCookie(TOKEN_KEY)
}

export const BACK_URL: string = (() => {
    if (import.meta.env.DEV) {
        const appUrl = import.meta.env.VITE_APP_URL
        if (appUrl) {
            return appUrl
        }
    }
    const host = window.location.host
    return `http://${host}`
})()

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

export const WEB_URL = (() => {
    const host = window.location.host
    return `http://${host}`
})()

const $axios = axios.create({
    baseURL: APP_URL,
})

$axios.interceptors.request.use(
    (config) => {
        const token = getTokenSync()
        if (token) {
            config.headers[TOKEN_KEY] = `${token}`
        }
        return config
    },
    (error) => {
        return Promise.reject(error)
    },
)

$axios.interceptors.response.use(
    (res) => {
        return res
    },
    (error) => {
        const status = error.response?.status || error.status
        console.log('status', status, error, Date.now())
        if (status == 401) {
            removeToken()
            router.navigate('/login', {
                replace: true,
            })
        }
        const message = error.response?.data || error.message
        notifications.show({
            color: 'red',
            title: '请求失败',
            message: `${message}`,
        })
        console.error('error', error, message)
        throw new Error(message)
    },
)

export { $axios }
