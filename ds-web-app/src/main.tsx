import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App.tsx'
import '@assets/tailwind.css'
import '@assets/shadcn-theme/style.css'
import '@mantine/core/styles.css'
import '@mantine/core/styles/baseline.css'
import '@mantine/notifications/styles.css'
import { shadcnCssVariableResolver } from '@assets/shadcn-theme/cssVariableResolver.ts'
import { shadcnTheme } from '@assets/shadcn-theme/theme.ts'
import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { ModalsProvider } from '@mantine/modals'
import { Provider } from 'jotai'
import { store } from './store/index.ts'

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <MantineProvider theme={shadcnTheme} cssVariablesResolver={shadcnCssVariableResolver}>
            <Notifications />
            <ModalsProvider>
                <Provider store={store}>
                    <App />
                </Provider>
            </ModalsProvider>
        </MantineProvider>
    </StrictMode>,
)
