// 引入组件库的少量全局样式变量
import 'tdesign-vue-next/es/style/index.css';
import 'tdesign-vue-next/dist/reset.css';

import { createApp } from 'vue'
import App from './App.vue'
import {$axios} from "./utils/init-axios";



const app = createApp(App)
app.config.globalProperties.$axios = $axios;
app.mount('#app')
