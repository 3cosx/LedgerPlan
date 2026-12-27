import { useEffect, useState, type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { Navigation } from './components/Navigation'
import { Feedback, Skeleton } from './components/ui'
import { useWait } from './lib/feedback'
import { dateKey, parseDay } from './lib/format'
import type { Ledger } from './lib/api'
import { useWorkspace } from './lib/workspace'
import { Accounts } from './pages/Accounts'
import { Budgets } from './pages/Budgets'
import { Planner } from './pages/Planner'
import { Transactions } from './pages/Transactions'

export function App() {
  const { session, canPlan, canBook } = useWorkspace()
  const [calendarOpen, calendar] = useState(false)
  const [now, setNow] = useState(() => new Date())
  useEffect(() => {
    const timer = window.setInterval(() => setNow(new Date()), 30000)
    return () => window.clearInterval(timer)
  }, [])
  const location = useLocation()
  const navigate = useNavigate()
  const today = dateKey(now)
  const selected = new URLSearchParams(location.search).get('date')
  const date = selected && /^[1-9]\d{3}-\d\d-\d\d$/.test(selected) && dateKey(parseDay(selected)) === selected ? selected : today
  const chooseDate = (next: string) => navigate(next === today ? '/' : `/?date=${next}`, { replace: location.pathname === '/' })

  return <div className="app-shell" key={session?.userId ?? 'demo'}>
    <Navigation {...{ today, date, chooseDate, calendarOpen, calendar }} />
    <main className="page" key={location.pathname}>
      <Routes>
        <Route path="/" element={!canPlan && canBook ? <Navigate to="/transactions" replace /> :
          <Planner {...{ now, date, chooseDate }} openCalendar={() => calendar(true)} />} />
        <Route path="/transactions" element={<WithLedger>{(ledger) => <Transactions ledger={ledger} />}</WithLedger>} />
        <Route path="/accounts" element={<WithLedger>{(ledger) => <Accounts ledger={ledger} />}</WithLedger>} />
        <Route path="/budgets" element={<WithLedger>{(ledger) => <Budgets ledger={ledger} />}</WithLedger>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </main>
  </div>
}

function WithLedger({ children }: { children: (ledger: Ledger) => ReactNode }) {
  const { api, canBook } = useWorkspace()
  const ledger = useQuery({ queryKey: ['ledger'], queryFn: ({ signal }) => api.getLedger(signal), enabled: canBook })
  const wait = useWait(ledger.isPending)
  const { pathname } = useLocation()
  if (!canBook) return <Navigate to="/" replace />
  if (wait.waiting) return <div className="page-placeholder" aria-busy="true">
    <Skeleton kind="metrics" visible={wait.visible} />
    <Skeleton kind={pathname === '/transactions' ? 'table' : 'cards'} visible={wait.visible} />
  </div>
  if (!ledger.data) return <Feedback error={ledger.error} retry={() => void ledger.refetch()} />
  return <><Feedback error={ledger.error} retry={() => void ledger.refetch()} />{children(ledger.data)}</>
}
