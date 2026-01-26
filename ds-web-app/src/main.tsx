import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@assets/tailwind.css'
import '@assets/shadcn-theme/style.css'
import '@mantine/core/styles.css'
import '@mantine/core/styles/baseline.css'
import '@mantine/notifications/styles.css'
import { shadcnCssVariableResolver } from '@assets/shadcn-theme/cssVariableResolver'
import { shadcnTheme } from '@assets/shadcn-theme/theme'
import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { ModalsProvider } from '@mantine/modals'
import { Provider } from 'jotai'
import { store } from './store/index'
import { RouterProvider } from 'react-router'
import { router } from './routes'
import '@utils/initMonacoEditor'

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <MantineProvider theme={shadcnTheme} cssVariablesResolver={shadcnCssVariableResolver}>
            <Notifications />
            <ModalsProvider>
                <Provider store={store}>
                    <RouterProvider router={router} />
                </Provider>
            </ModalsProvider>
        </MantineProvider>
    </StrictMode>,
)
