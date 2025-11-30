// 引入组件库的少量全局样式变量
import 'tdesign-vue-next/es/style/index.css'
import 'tdesign-vue-next/dist/reset.css'
// 引入全局样式
import './style.scss'

import { createApp } from 'vue'
import App from './App.vue'
import { $axios } from './utils/init-axios'

function enterApp() {
    const app = createApp(App)
    app.config.globalProperties.$axios = $axios
    app.mount('#app')
}

if (import.meta.env.DEV) {
    // 获取搜索参数
    const params = new URLSearchParams(window.location.search)
    $axios
        .get('/api/policy', {
            params: {
                sceneId: params.get('sceneId'),
            },
        })
        .finally(() => {
            enterApp()
        })
} else {
    enterApp()
}
