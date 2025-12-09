import axios from 'axios'
import { $visitMode } from '@/store/visit'
import { MessagePlugin } from 'tdesign-vue-next'

/**
 * 后端接口地址
 */
export const APP_URL: string = (() => {
    // 先取vite环境变量
    const appUrl = import.meta.env.VITE_APP_URL
    if (appUrl) {
        return appUrl
    }
    // 根据location取host
    const host = window.location.host
    return `http://${host}`
})()

const $axios = axios.create()

$axios.interceptors.response.use(function (res) {
    // 获取session
    $visitMode.value = res.headers['db-sync-visit']
    // 错误提示
    if (res.status >= 400) {
        const message = res.data?.message || res.statusText
        MessagePlugin.error(`[${res.status}]${message}`)
        throw new Error(message)
    }

    return res
})

export { $axios }
