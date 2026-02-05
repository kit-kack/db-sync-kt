import { createHashRouter, replace } from 'react-router'
import { loginAction, loginLoader, LoginPage } from './pages/login/route'
import { Page404, RootLayout } from './pages/root'
import { dashboardClientLoader, DashboardLayout } from './pages/dashboard/layout'
import { sceneClientLoader, ScenePage } from './pages/scene/route'
import { notifications } from '@mantine/notifications'
import { sceneConfigClientLoader, SceneConfigPage } from './pages/config/route'
import { getTokenSync } from './utils/init-axios'
import { UsersPage } from './pages/users/route'

export const router = createHashRouter([
    {
        path: '/',
        Component: RootLayout,
        errorElement: <Page404 />,

        children: [
            {
                index: true,
                middleware: [indexMiddleware],
            },
            {
                middleware: [authMiddleware],
                loader: dashboardClientLoader,
                Component: DashboardLayout,
                children: [
                    {
                        path: '/dashboard',
                        index: true,
                    },
                    {
                        path: '/scene/:sceneId',
                        loader: sceneClientLoader,
                        Component: ScenePage,
                    },
                    {
                        path: '/config/:sceneId',
                        Component: SceneConfigPage,
                        loader: sceneConfigClientLoader,
                    },
                    {
                        path: '/users',
                        Component: UsersPage,
                    },
                ],
            },
            {
                path: 'login',
                action: loginAction,
                loader: loginLoader,
                Component: LoginPage,
            },
        ],
    },
])

router.subscribe((state) => {
    console.log(state)
    if (state.errors) {
        notifications.show({ title: '路由发生错误', message: state.errors[0].data })
    }
})

async function indexMiddleware() {
    // 开发环境不进行路由跳转
    // if (import.meta.env.DEV) {
    //     return
    // }
    if (getTokenSync()) {
        return replace('/dashboard')
    }
    return replace('/login')
}

async function authMiddleware() {
    // 开发环境不进行路由跳转
    // if (import.meta.env.DEV) {
    //     return
    // }
    if (!getTokenSync()) {
        throw replace('/login')
    }
}
