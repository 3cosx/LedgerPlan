import { useQueryClient } from '@tanstack/react-query'
import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react'
import { authApi, createGatewayApi, type LedgerApi, type Session } from './api'
import { demoApi } from './demo'

interface Workspace {
  api: LedgerApi
  session: Session | null
  canPlan: boolean
  canBook: boolean
  connect: (session: Session) => void
  disconnect: () => Promise<void>
}

const key = 'ledgerplan-session'
const WorkspaceContext = createContext<Workspace | null>(null)

export function WorkspaceProvider({ children }: { children: ReactNode }) {
  const client = useQueryClient()
  const [session, setSession] = useState<Session | null>(() => {
    const stored = sessionStorage.getItem(key)
    return stored ? JSON.parse(stored) as Session : null
  })
  const clear = useCallback(() => {
    sessionStorage.removeItem(key)
    client.clear()
    setSession(null)
  }, [client])
  const api = useMemo(() => session ? createGatewayApi(session.token, clear) : demoApi, [session, clear])

  function connect(next: Session) {
    sessionStorage.setItem(key, JSON.stringify(next))
    client.clear()
    setSession(next)
  }

  async function disconnect() {
    if (session) await authApi.logout(session.token)
    clear()
  }

  return <WorkspaceContext.Provider value={{ api, session, connect, disconnect,
    canBook: session === null || session.permissions.includes('bookkeeping:manage'),
    canPlan: session === null || session.permissions.includes('plan:manage'),
  }}>{children}</WorkspaceContext.Provider>
}

export function useWorkspace() {
  const workspace = useContext(WorkspaceContext)
  if (!workspace) throw new Error('WorkspaceProvider is required')
  return workspace
}
