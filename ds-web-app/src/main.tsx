import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { store } from './store/index'
import { Provider } from 'jotai'
import App from './App'

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <Provider store={store}>
            <App />
        </Provider>
    </StrictMode>,
)
