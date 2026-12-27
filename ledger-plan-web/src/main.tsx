import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import '@fontsource/inter/latin-400.css'
import '@fontsource/inter/latin-500.css'
import '@fontsource/inter/latin-600.css'
import '@fontsource/inter/latin-700.css'
import { App } from './App'
import { WorkspaceProvider } from './lib/workspace'
import './styles.css'

const client = new QueryClient({ defaultOptions: { queries: { retry: false, networkMode: 'always', staleTime: 20_000 } } })

createRoot(document.getElementById('root')!).render(
  <StrictMode><QueryClientProvider client={client}><BrowserRouter><WorkspaceProvider>
    <App />
  </WorkspaceProvider></BrowserRouter></QueryClientProvider></StrictMode>,
)
