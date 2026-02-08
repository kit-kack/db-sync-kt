import '@assets/tailwind.css'
import '@assets/shadcn-theme/style.css'
import '@mantine/core/styles.css'
import '@mantine/core/styles/baseline.css'
import '@mantine/notifications/styles.css'
import '@gfazioli/mantine-list-view-table/styles.layer.css'
import { shadcnCssVariableResolver } from '@assets/shadcn-theme/cssVariableResolver'
import { shadcnTheme } from '@assets/shadcn-theme/theme'
import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { ModalsProvider } from '@mantine/modals'

import { RouterProvider } from 'react-router'
import { router } from './routes'
import '@utils/initMonacoEditor'
import { useAtomValue } from 'jotai'
import { $theme } from './store/ui'

function App() {
    const theme = useAtomValue($theme)

    return (
        <>
            <MantineProvider
                theme={shadcnTheme}
                forceColorScheme={theme}
                cssVariablesResolver={shadcnCssVariableResolver}
            >
                <Notifications />
                <ModalsProvider>
                    <RouterProvider router={router} />
                </ModalsProvider>
            </MantineProvider>
        </>
    )
}

export default App
