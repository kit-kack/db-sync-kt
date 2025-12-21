// 引入组件库的少量全局样式变量
import 'tdesign-vue-next/es/style/index.css'
import 'tdesign-vue-next/dist/reset.css'
// 引入全局样式
import './style.css'

import { createApp } from 'vue'
import App from './App.vue'
import { $axios } from './utils/init-axios'

function enterApp() {
    const app = createApp(App)
    app.config.globalProperties.$axios = $axios
    app.mount('#app')
}

try {
    if (import.meta.env.MODE === 'development') {
        // 获取搜索参数
        const params = new URLSearchParams(window.location.search)
        const isAdminRequest = params.get('sceneId') === 'admin'
        const url = isAdminRequest ? import.meta.env.VITE_ADMIN_URL : '/db-sync'
        $axios
            .get(url, {
                headers: {
                    'ds-ignore-redirect': 'on',
                },
            })
            .finally(() => {
                enterApp()
            })
    } else if (import.meta.env.MODE === 'isolate' || import.meta.env.MODE === 'utools') {
        let appUrl, adminVisitUrl, adminAccount, adminPassword
        if (import.meta.env.MODE === 'isolate') {
            appUrl = localStorage.getItem('appUrl')
            adminVisitUrl = localStorage.getItem('adminVisitUrl')
            adminAccount = localStorage.getItem('adminAccount')
            adminPassword = localStorage.getItem('adminPassword')
        } else if (import.meta.env.MODE === 'utools') {
            appUrl = utools.dbStorage.getItem('appUrl')
            adminVisitUrl = utools.dbCryptoStorage.getItem('adminVisitUrl')
            adminAccount = utools.dbCryptoStorage.getItem('adminAccount')
            adminPassword = utools.dbCryptoStorage.getItem('adminPassword')
        }

        const isAdminEnabled = appUrl && adminVisitUrl && adminAccount && adminPassword

        try {
            if (isAdminEnabled) {
                $axios
                    .get(adminVisitUrl, {
                        headers: {
                            'ds-ignore-redirect': 'on',
                            Authorization: `Basic ${window.btoa(`${adminAccount}:${adminPassword}`)}`,
                        },
                    })
                    .finally(() => {
                        enterApp()
                    })
            } else {
                $axios
                    .get('/db-sync', {
                        headers: {
                            'ds-ignore-redirect': 'on',
                        },
                    })
                    .finally(() => {
                        enterApp()
                    })
            }
        } catch (error) {
            console.error('Error during admin check:', error)
            enterApp()
        }
    } else {
        enterApp()
    }
} catch (error) {
    console.error('Error during app initialization:', error)
    document.body.innerHTML = '<div>Error during app initialization</div>' + error
}
