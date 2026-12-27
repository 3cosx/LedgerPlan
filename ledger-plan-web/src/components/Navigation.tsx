import * as Menu from '@radix-ui/react-dropdown-menu'
import { useQuery } from '@tanstack/react-query'
import { Bell, CalendarDays, ChartNoAxesCombined, ChevronDown, CircleUserRound, Home, ListChecks,
  LogIn, LogOut, Plus, ReceiptText, Search, Wallet } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom'
import { LoginModal } from './LoginModal'
import { Button, Feedback, IconButton, Modal, Skeleton } from './ui'
import { TransactionEditor } from './TransactionEditor'
import type { Account, Ledger, Task } from '../lib/api'
import { dayLabel, money } from '../lib/format'
import { useAction, useWait } from '../lib/feedback'
import { useEditor } from '../lib/useEditor'
import { useWorkspace } from '../lib/workspace'
import { AccountEditor } from '../pages/Accounts'
import { Calendar, TaskEditor, type TaskDraft } from './TaskEditor'

const sections = [
  { name: '日程规划', short: '日程', url: '/', icon: ListChecks },
  { name: '交易流水', short: '流水', url: '/transactions', icon: ReceiptText },
  { name: '月度预算', short: '预算', url: '/budgets', icon: ChartNoAxesCombined },
  { name: '资金账户', short: '账户', url: '/accounts', icon: Wallet },
]

interface NavigationProps {
  today: string
  date: string
  chooseDate: (date: string) => void
  calendarOpen: boolean
  calendar: (open: boolean) => void
}

export function Navigation({ today, date, chooseDate, calendarOpen, calendar }: NavigationProps) {
  const { api, session, disconnect, canPlan, canBook } = useWorkspace()
  const [login, setLogin] = useState(false)
  const [finder, setFinder] = useState<'search' | 'pending'>()
  const expense = useEditor<never>()
  const task = useEditor<TaskDraft>()
  const account = useEditor<Account>()
  const logout = useAction({ mutationFn: disconnect })
  const ledger = useQuery({ queryKey: ['ledger'], queryFn: ({ signal }) => api.getLedger(signal), enabled: canBook })
  const name = session ? session.nickname : 'Mira'
  const pages = sections.filter(({ url }) => url === '/' ? canPlan : canBook && (url !== '/budgets' || canPlan))
  const create = () => canPlan ? task.edit({ date }) : expense.edit()
  const openAccount = () => account.edit()
  const closeFinder = () => setFinder(undefined)

  useEffect(() => {
    function keyboard(event: KeyboardEvent) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k' && !document.querySelector('[role="dialog"]')) {
        event.preventDefault()
        setFinder('search')
      }
    }
    window.addEventListener('keydown', keyboard)
    return () => window.removeEventListener('keydown', keyboard)
  }, [])

  const sessionControl = session ?
    <Button kind="ghost" disabled={logout.isPending} spinning={logout.spinning} onClick={() => logout.mutate()}><LogOut size={16} /> 退出</Button> :
    <Button kind="ghost" onClick={() => setLogin(true)}><LogIn size={16} /> 登录</Button>

  return <>
    <aside className="sidebar">
      <Link to={canPlan ? '/' : '/transactions'} className="brand" aria-label="LedgerPlan 首页">
        <img src="/ledgerplan.svg" alt="" width="28" height="28" />LedgerPlan
      </Link>
      <nav className="desktop-nav" aria-label="主导航">
        {canPlan && <button className="nav-link" aria-label="回到今天" onClick={() => chooseDate(today)}><Home />今天</button>}
        {pages.map(({ name, url, icon: Icon }) => <NavLink key={url} to={url} end className="nav-link">
          <Icon />{name}
        </NavLink>)}
        {canPlan && <button className="nav-link nav-calendar" onClick={() => calendar(true)}><CalendarDays />日历</button>}
      </nav>
      {ledger.data && <AccountLinks ledger={ledger.data} create={openAccount} />}
      <div className="side-footer">
        <span className="mode-label"><CircleUserRound size={16} />
          {session ? <><span className="sr-only">已连接</span>{name}</> : '演示模式'}</span>
        {sessionControl}
      </div>
    </aside>
    <header className="topbar">
      <button className="jump-search" aria-label="搜索或跳转" onClick={() => setFinder('search')}>
        <Search size={16} /> <span>搜索或跳转至…</span><kbd>Ctrl K</kbd>
      </button>
      <div className="topbar-actions">
        {(canBook || canPlan) && <div className="split">
          <Button onClick={create}><Plus size={16} /> {canPlan ? '新建任务' : '记一笔'}</Button>
          <Menu.Root>
            <Menu.Trigger className="more-create" aria-label="更多新建操作"><ChevronDown size={15} /></Menu.Trigger>
            <Menu.Portal>
              <Menu.Content className="popup" align="end" sideOffset={6}>
                {canPlan && <Menu.Item onSelect={() => task.edit({ date })}><ListChecks />新建任务</Menu.Item>}
                {canBook && <Menu.Item onSelect={() => expense.edit()}><ReceiptText />记一笔</Menu.Item>}
                {ledger.data && <Menu.Item onSelect={openAccount}><Wallet />新建账户</Menu.Item>}
              </Menu.Content>
            </Menu.Portal>
          </Menu.Root>
        </div>}
        {canPlan && <IconButton icon={Bell} label="查看今日待办" onClick={() => setFinder('pending')} />}
        <Menu.Root>
          <Menu.Trigger className="profile-avatar" aria-label="个人菜单">{name.slice(0, 1).toUpperCase()}</Menu.Trigger>
          <Menu.Portal>
            <Menu.Content className="popup" align="end" sideOffset={6}>
              <Menu.Label>{session ? session.email : '演示模式 · 数据保存在当前浏览器'}</Menu.Label>
              {session ? <Menu.Item disabled={logout.isPending} onSelect={() => logout.mutate()}><LogOut />退出</Menu.Item>
                : <Menu.Item onSelect={() => setLogin(true)}><LogIn />登录</Menu.Item>}
            </Menu.Content>
          </Menu.Portal>
        </Menu.Root>
      </div>
    </header>
    <Feedback error={logout.error} />
    <nav className="mobile-nav" aria-label="主导航">{pages.map(({ short, url, icon: Icon }) =>
      <NavLink key={url} to={url} end><Icon size={20} /><span>{short}</span></NavLink>)}</nav>
    <LoginModal open={login} onClose={() => setLogin(false)} />
    <Modal title="选择日期" description="查看任意一天的任务。" open={calendarOpen} onClose={() => calendar(false)}>
      <Calendar key={date} selected={date} today={today} onSelect={(next) => { chooseDate(next); calendar(false) }} />
    </Modal>
    <Finder key={finder} mode={finder} date={finder === 'pending' ? today : date} pages={pages}
      onEdit={(item) => task.edit({ date: item.plannedDate, task: item })} close={closeFinder} />
    {task.value && <TaskEditor key={task.version} {...task.value} open={task.open} close={task.close} created={chooseDate} />}
    {account.version > 0 && ledger.data && <AccountEditor key={account.version} ledgerId={ledger.data.id}
      open={account.open} close={account.close} />}
    {expense.version > 0 && <TransactionEditor key={expense.version} open={expense.open} close={expense.close} />}
  </>
}

function AccountLinks({ ledger, create }: { ledger: Ledger; create: () => void }) {
  const { api } = useWorkspace()
  const accounts = useQuery({ queryKey: ['accounts', ledger.id], queryFn: ({ signal }) => api.getAccounts(ledger.id, signal) })
  const location = useLocation()
  const active = location.pathname === '/transactions' && new URLSearchParams(location.search).get('accountId')
  return <section className="account-links" aria-label="账户快捷入口">
    <div className="side-label">我的账户<IconButton icon={Plus} label="添加资金账户" onClick={create} /></div>
    {accounts.data?.filter((item) => !item.archived).map((item) =>
      <Link className="nav-link" key={item.id} to={`/transactions?accountId=${item.id}`}
        aria-current={active === String(item.id) ? 'true' : undefined}>
        <i /><span>{item.accountName}</span><small>{money(item.balance, ledger.currency)}</small>
      </Link>)}
    {accounts.data?.length === 0 && <button className="nav-link" onClick={create}><Plus />添加账户</button>}
  </section>
}

function Finder({ date, pages, mode, onEdit, close }: {
  date: string; pages: typeof sections; mode?: 'search' | 'pending'; onEdit: (task: Task) => void; close: () => void;
}) {
  const { api, canPlan, canBook } = useWorkspace()
  const [search, setSearch] = useState('')
  const navigate = useNavigate()
  const day = useQuery({ queryKey: ['plan', date], queryFn: ({ signal }) => api.getDay(date, signal), enabled: !!mode && canPlan })
  const wait = useWait(!!mode && canPlan && day.isPending)
  const text = search.trim().toLowerCase()
  const hint = !canPlan ? '搜索流水备注' : canBook ? '搜索当日任务、地点或流水备注' : '搜索当日任务或地点'
  const tasks = day.data?.tasks.filter((item) => mode === 'pending' ? !item.completed :
    item.title.toLowerCase().includes(text) || item.location?.toLowerCase().includes(text))

  return <Modal title={mode === 'pending' ? '今日待办' : '搜索或跳转'} description={dayLabel(date, true)}
    open={!!mode} onClose={close}>
    <div className="finder">
      {mode === 'search' && <>
        <input type="search" autoFocus maxLength={50} aria-label="搜索内容" placeholder={hint}
          value={search} onChange={(event) => setSearch(event.target.value)} />
        {pages.filter((page) => page.name.includes(text)).map(({ url, name, icon: Icon }) =>
          <Link key={url} to={url} onClick={close}><Icon size={16} />{name}</Link>)}
        {text && canBook && <button onClick={() => { navigate('/transactions?keyword=' + encodeURIComponent(search.trim())); close() }}>
          <Search size={16} />搜索流水中的“{search.trim()}”
        </button>}
      </>}
      {wait.waiting ? <Skeleton kind="table" visible={wait.visible} /> : <>
        <Feedback error={day.error} retry={() => void day.refetch()} />
        {tasks?.map((item) => <button key={item.id} onClick={() => { onEdit(item); close() }}>
          <ListChecks size={16} /><span>{item.title}</span><time>{item.startTime?.slice(0, 5)}</time>
        </button>)}
        {text && tasks?.length === 0 && mode === 'search' && <p className="muted">当天没有匹配的任务</p>}
        {tasks?.length === 0 && mode === 'pending' && <p className="muted">今天没有待完成的任务</p>}
      </>}
    </div>
  </Modal>
}
