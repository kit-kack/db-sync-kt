import { createHashRouter, replace } from 'react-router'
import { loginAction, loginLoader, LoginPage } from './pages/login/route'
import { RootLayout } from './pages/root'
import { getTokenSync } from './utils/init-axios'
import { dashboardClientLoader, DashboardLayout } from './pages/dashboard/layout'
import { sceneClientLoader, ScenePage } from './pages/dashboard/(scene)/route'

export const router = createHashRouter([
    {
        path: '/',
        Component: RootLayout,
        children: [
            {
                index: true,
                middleware: [indexMiddleware],
            },
            {
                path: 'dashboard',
                middleware: [authMiddleware],
                loader: dashboardClientLoader,
                Component: DashboardLayout,
                children: [
                    {
                        path: ':sceneId',
                        loader: sceneClientLoader,
                        Component: ScenePage,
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

async function indexMiddleware() {
    if (getTokenSync()) {
        return replace('/dashboard')
    }
    return replace('/login')
}

async function authMiddleware() {
    if (!getTokenSync()) {
        throw replace('/login')
    }
}
