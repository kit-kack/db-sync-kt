import { createHashRouter, replace } from 'react-router'
import { loginAction, loginLoader, LoginPage } from './pages/login/route'
import { RootLayout } from './pages/root'
import { dashboardClientLoader, DashboardLayout } from './pages/dashboard/layout'
import { notifications } from '@mantine/notifications'
import { sceneConfigClientLoader, SceneConfigPage } from './pages/config/route'
import { getTokenSync } from './utils/init-axios'
import { usersClientLoader, UsersPage } from './pages/users/route'
import { resolveInviteToSession } from './utils/invite'
import { ErrorPage404 } from './pages/defaults/404/index'
import { HomePage } from './pages/defaults/index'
import { ALL_GROUPS } from './pages/modules/all-groups'

export const router = createHashRouter([
    {
        path: '/',
        Component: RootLayout,
        errorElement: <ErrorPage404 />,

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
                        Component: HomePage,
                    },
                    {
                        path: '/s/:sceneId',
                        children: Object.values(ALL_GROUPS),
                    },
                    // {
                    //     path: '/scene/:sceneId',
                    //     loader: sceneClientLoader,
                    //     Component: ScenePage,
                    // },
                    {
                        path: '/config/:sceneId',
                        Component: SceneConfigPage,
                        loader: sceneConfigClientLoader,
                    },
                    {
                        path: '/users',
                        Component: UsersPage,
                        loader: usersClientLoader,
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
        const error = state.errors[0]
        if (error.internal && error.status == 404) {
            // notifications.show({ message: '页面不存在' })
            return
        }
        notifications.show({ title: '页面请求失败', message: error.data })
    }
})

async function indexMiddleware() {
    resolveInviteToSession()
    if (!getTokenSync()) {
        throw replace('/login')
    }
    return replace('/dashboard')
}

async function authMiddleware() {
    if (!getTokenSync()) {
        throw replace('/login')
    }
}
