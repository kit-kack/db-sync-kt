import {createHashRouter, replace} from 'react-router'
import {loginAction, loginLoader, LoginPage} from './pages/login/route'
import {RootLayout} from './pages/root'
import {dashboardClientLoader, DashboardLayout} from './pages/dashboard/layout'
import {getTokenSync} from './utils/init-axios'
import {miscClientLoader, MiscPage} from './pages/misc/route'
import {InterceptorPage} from './pages/interceptor/route'
import {InvitePage, inviteClientLoader} from './pages/invite/route'
import {peekInviteFromSession, resolveInviteToSession} from './utils/invite'
import {ErrorPage404} from './pages/defaults/404/index'
import {HomePage} from './pages/defaults/index'
import {ALL_GROUPS} from './pages/modules/all-groups'

export const router = createHashRouter([
    {
        path: '/',
        Component: RootLayout,
        errorElement: <ErrorPage404 />,

        children: [
            {
                index: true,
                loader: indexLoader,
                Component: IndexPlaceholder,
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
                        path: '/misc',
                        Component: MiscPage,
                        loader: miscClientLoader,
                    },
                    {
                        path: '/interceptor',
                        Component: InterceptorPage,
                    },
                ],
            },
            {
                path: 'login',
                action: loginAction,
                loader: loginLoader,
                Component: LoginPage,
            },
            {
                path: 'invite',
                loader: inviteClientLoader,
                Component: InvitePage,
            },
        ],
    },
])

router.subscribe((state) => {
    if (state.errors) {
        console.error('router error', state.errors)
    }
})

function IndexPlaceholder() {
    return null
}

async function indexLoader() {
    const inviteCode = resolveInviteToSession()
    if (!getTokenSync()) {
        throw replace('/login')
    }
    if (inviteCode || peekInviteFromSession()) {
        throw replace('/invite')
    }
    return replace('/dashboard')
}

async function authMiddleware() {
    if (!getTokenSync()) {
        throw replace('/login')
    }
}
