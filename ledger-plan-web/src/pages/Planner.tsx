import * as Menu from '@radix-ui/react-dropdown-menu'
import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { useMutation, useMutationState, useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarDays, Check, ChevronDown, ChevronLeft, ChevronRight, CircleCheckBig, Clock3, CornerDownLeft,
  List, MapPin, Plus, ReceiptText, RefreshCw, Settings2, Wallet, X } from 'lucide-react'
import { Link } from 'react-router-dom'
import { TaskEditor, weekdays, type TaskDraft } from '../components/TaskEditor'
import { TransactionEditor } from '../components/TransactionEditor'
import { Button, Empty, Feedback, IconButton, Skeleton, PageHeading, PanelHeading } from '../components/ui'
import type { DailyPlan, Task, TaskExpense } from '../lib/api'
import { dateKey, dayLabel, money, offsetDay, parseDay, timeInputValue } from '../lib/format'
import { useAction, useWait } from '../lib/feedback'
import { requestId } from '../lib/submission'
import { useWorkspace } from '../lib/workspace'
import { useEditor } from '../lib/useEditor'

const filters = { all: '全部任务', pending: '待完成', completed: '已完成' }
type Filter = keyof typeof filters

export function Planner({ now, date, chooseDate, openCalendar }: {
  now: Date; date: string; chooseDate: (date: string) => void; openCalendar: () => void;
}) {
  const today = dateKey(now)
  const tomorrow = offsetDay(today, 1)
  const [filter, setFilter] = useState<Filter>('all')
  const [quick, setQuick] = useState(false)
  const [hourly, setHourly] = useState(false)
  const [notice, setNotice] = useState<{ message: string; undo?: Task; href?: string }>()
  useEffect(() => {
    if (!notice) return
    const timer = window.setTimeout(() => setNotice(undefined), 5000)
    return () => window.clearTimeout(timer)
  }, [notice])
  const editor = useEditor<TaskDraft>()
  const transaction = useEditor<Task>()
  const { api, session, canPlan, canBook } = useWorkspace()
  const client = useQueryClient()
  const day = useQuery({ queryKey: ['plan', date], queryFn: ({ signal }) => api.getDay(date, signal), enabled: canPlan })
  const wait = useWait(day.isPending)
  const [failed, setFailed] = useState<{ task: Task; error: Error }>()
  const pending = useMutationState({
    filters: { mutationKey: ['complete-task'], status: 'pending' },
    select: (item) => item.state.variables as Task,
  })
  const completion = useMutation({
    mutationKey: ['complete-task'],
    networkMode: 'always',
    mutationFn: (task: Task) => api.completeTask(task.id, !task.completed),
    onMutate: async (task: Task) => {
      setFailed(undefined)
      await client.cancelQueries({ queryKey: ['plan', task.plannedDate] })
    },
    onSuccess: (_, task) => {
      client.setQueryData<DailyPlan>(['plan', task.plannedDate], (old) => old && {
        ...old, tasks: old.tasks.map((item) => item.id === task.id ? { ...item, completed: !task.completed } : item),
      })
    },
    onError: (error, task) => setFailed({ task, error }),
  })

  useEffect(() => {
    setFailed(undefined)
    setFilter('all')
    setNotice(undefined)
    setQuick(false)
  }, [date])
  const sync = useAction({ mutationFn: () => day.refetch({ throwOnError: true }),
    onSuccess: () => setNotice({ message: '日程已刷新' }) })

  if (!canPlan) return <>
    <PageHeading title="日程规划" subline={dayLabel(date, true)} />
    <section className="panel"><Empty icon={Settings2} title="当前账号没有日程权限" /></section>
  </>

  // Pending changes overlay only their own task. On failure the confirmed value is still in the cache.
  const toggles = new Map(pending.map((task) => [task.id, !task.completed]))
  const tasks = (day.data?.tasks ?? []).map((task) =>
    ({ ...task, completed: toggles.get(task.id) ?? task.completed }))
  const visible = tasks.filter((task) => filter === 'all' || task.completed === (filter === 'completed'))
  const scheduled = visible.filter((task) => task.startTime !== null)
  const unscheduled = visible.filter((task) => task.startTime === null)
  const currentTime = timeInputValue(now).slice(11)
  const nextTask = tasks.find((task) => !task.completed && task.startTime &&
    (date > today || (date === today && task.startTime.slice(0, 5) >= currentTime)))
  const expenses = new Map(day.data?.expenses.map((item) => [item.taskId, item]))
  const edit = (task: Task) => editor.edit({ date, task })
  const drawTask = (task: Task) => <TaskRow key={task.id} task={task} next={task.id === nextTask?.id} past={date < today || (date === today && !!task.startTime && task.startTime.slice(0, 5) < currentTime)}
    busy={toggles.has(task.id)} onEdit={() => edit(task)}
    onBook={canBook ? () => transaction.edit(task) : undefined} expense={expenses.get(task.id)}
    onComplete={() => completion.mutate(task, { onSuccess: () =>
      setNotice({ message: task.completed ? '已恢复待办' : '任务已完成', undo: { ...task, completed: !task.completed } }),
    })} />

  const heading = date === today ? '今日' : date === tomorrow ? '明日' : '当日'
  const greeting = now.getHours() < 12 ? '早上好' : now.getHours() < 18 ? '下午好' : '晚上好'
  const completed = tasks.filter((task) => task.completed).length
  const totals = day.data && Object.entries(day.data.estimatedTotals)
  const ready = !wait.waiting && day.data
  const dayTitle = date === today ? `${greeting}，${session ? session.nickname : 'Mira'}` : heading + '安排'

  return <div className="planner">
    <header className="page-heading enter">
      <div>
        <button className="date-label" type="button" aria-label="日历选日" onClick={openCalendar}>
          {dayLabel(date, date.slice(0, 4) !== today.slice(0, 4))}<ChevronDown size={14} />
        </button>
        <h1>{dayTitle}</h1>
      </div>
      <div className="planner-actions">
        {canBook && <Button kind="secondary" onClick={() => transaction.edit()}><ReceiptText size={16} /> 记一笔</Button>}
        <Button kind="secondary" aria-expanded={quick} onClick={() => setQuick(!quick)}><Plus size={16} /> 快速添加</Button>
      </div>
    </header>
    {quick && <QuickAdd key={date} date={date} close={() => setQuick(false)}
      onAdded={() => { setFilter('all'); setHourly(false); setQuick(false) }} />}
    <div className="day-stats panel enter" aria-label={heading + '概览'}>
      <span><Clock3 /><strong>{ready && tasks.length - completed}</strong> 待完成</span>
      <span><CircleCheckBig /><strong>{ready && completed}</strong> 已完成</span>
      <span><Wallet /><strong>{ready && totals && (totals.length
        ? totals.map(([currency, sum]) => money(sum, currency)).join(' · ') : '暂无')}</strong> 预计花费</span>
    </div>

    <section className="panel agenda enter" aria-label="时间安排">
      <div className="agenda-toolbar">
        <h2><List size={16} />{heading}任务</h2>
        <Menu.Root>
          <Menu.Trigger className="filter-chip" aria-label={`筛选任务，${filters[filter]}`}>
            {filters[filter]}<ChevronDown size={13} />
          </Menu.Trigger>
          <Menu.Portal>
            <Menu.Content className="popup" align="start" sideOffset={5}>
              {Object.entries(filters).map(([value, label]) =>
                <Menu.Item key={value} onSelect={() => setFilter(value as Filter)}>
                  {label}{filter === value && <Check size={14} />}
                </Menu.Item>)}
            </Menu.Content>
          </Menu.Portal>
        </Menu.Root>
        <div className="head-tools">
          <IconButton icon={hourly ? List : Clock3} label={hourly ? '列表视图' : '按小时查看'}
            aria-pressed={hourly} onClick={() => setHourly(!hourly)} />
          <Button kind="secondary" disabled={sync.isPending || day.isFetching || pending.some((task) => task.plannedDate === date)} spinning={sync.spinning}
            onClick={() => sync.mutate()} aria-label="刷新日程"><RefreshCw size={16} /> <span>刷新</span></Button>
        </div>
      </div>
      {failed && failed.task.plannedDate === date && <Feedback error={failed.error} retry={() => completion.mutate(failed.task)} />}
      <div className="task-head task-grid" aria-hidden="true">
        <span>任务</span><span>时间与地点</span><span>状态</span>
      </div>
      {wait.waiting ? <Skeleton kind="agenda" visible={wait.visible} /> :
        <Feedback error={day.error} retry={() => void day.refetch()} />}
      {ready && <div key={date + filter + hourly} className="agenda-body enter">
        {hourly ? <><Timeline tasks={scheduled} renderTask={drawTask} onAdd={(time) => editor.edit({ date, time })} />
          {unscheduled.map(drawTask)}</> : visible.map(drawTask)}
        {!hourly && !visible.length && <Empty icon={CalendarDays}
          title={filter === 'all' ? '这天还没有安排' : '没有符合条件的任务'}
          action={filter === 'all' ? <Button kind="secondary" onClick={() => editor.edit({ date })}><Plus size={16} /> 添加第一项任务</Button> : undefined} />}
      </div>}
    </section>

    <div className="planner-bottom">
      <Schedule {...{ date, today, chooseDate, openCalendar, edit, wait }} tasks={day.data && tasks} />
      <DailyCost {...{ date, expenses, wait }} tasks={day.data?.tasks} book={canBook ? transaction.edit : undefined} />
    </div>

    {notice && <div role="status" className="notice enter">
      <Check size={17} />{notice.message}
      {notice.undo && <button disabled={toggles.has(notice.undo.id)} onClick={() => {
        if (notice.undo) completion.mutate(notice.undo)
        setNotice(undefined)
      }}>撤销</button>}
      {notice.href && <Link to={notice.href}>查看流水</Link>}
    </div>}
    {editor.value && <TaskEditor key={editor.version} {...editor.value} open={editor.open} close={editor.close} created={chooseDate} />}
    {transaction.version > 0 && <TransactionEditor key={transaction.version} fromTask={transaction.value}
      open={transaction.open} close={transaction.close} onSaved={(amount, taskId) => setNotice({
        message: `已记账 ${amount}`, href: taskId ? taskTransactions(taskId) : '/transactions',
      })} />}
  </div>
}

function Timeline({ tasks, renderTask, onAdd }: {
  tasks: Task[]; renderTask: (task: Task) => ReactNode; onAdd: (time: string) => void;
}) {
  const byHour = new Map<number, Task[]>()
  for (const task of tasks) {
    const hour = Number(task.startTime?.slice(0, 2))
    const list = byHour.get(hour)
    if (list) list.push(task)
    else byHour.set(hour, [task])
  }
  const first = Math.max(0, Math.min(9, ...byHour.keys()) - 1)
  const last = Math.min(23, Math.max(19, ...byHour.keys()) + 1)
  return <ol className="hour-grid" aria-label="按小时排列的任务">
    {Array.from({ length: last - first + 1 }, (_, index) => {
      const hour = first + index
      const entries = byHour.get(hour)
      const time = `${String(hour).padStart(2, '0')}:00`
      return <li key={hour} className="hour-row" data-empty={!entries}>
        {entries ? entries.map(renderTask) :
          <button className="hour-empty" aria-label={`在 ${time} 新建任务`} onClick={() => onAdd(time)}>
            <time>{time}</time><Plus size={15} /><span />
          </button>}
      </li>
    })}
  </ol>
}

function taskTransactions(id: number) {
  return `/transactions?planTaskId=${id}`
}

function TaskRow({ task, next, past, busy, expense, onEdit, onComplete, onBook }: {
  task: Task; next: boolean; past: boolean; busy: boolean; expense?: TaskExpense;
  onEdit: () => void; onComplete: () => void; onBook?: () => void;
}) {
  const status = task.completed ? '已完成' : !task.startTime ? '未定时间' : past ? '待完成' : next ? '下一项' : '已安排'
  const amount = expense ? money(expense.actualCost, expense.currency) :
    task.estimatedCost !== null && task.currency ? money(task.estimatedCost, task.currency) : undefined
  return <article className="task-row task-grid enter" data-done={task.completed} data-status={status}>
    <div className="task-cell">
      <button className="task-check" aria-pressed={task.completed} disabled={busy} onClick={onComplete}
        aria-label={`${task.completed ? '恢复待办' : '完成任务'}：${task.title}`}>
        <span>{task.completed && <Check size={13} strokeWidth={3} />}</span>
      </button>
      <button className="task-content" title={task.title} aria-label={`编辑：${task.title}`} onClick={onEdit}>{task.title}</button>
      {expense ? <Link className="cost-label cost-label--actual" to={taskTransactions(task.id)}
        aria-label={`查看${task.title}的支出`}>已记 {amount}</Link>
        : amount && <span className="cost-label" title="预计花费">{amount}</span>}
    </div>
    <button className="task-place" onClick={onEdit} aria-label={`修改时间与地点：${task.title}`}>
      {task.location ? <span className="location-dot"><MapPin size={13} /></span> : <Clock3 size={15} />}
      <time>{task.startTime ? task.startTime.slice(0, 5) : '未定'}</time>
      {task.location && <span className="place-name" title={task.location}>{task.location}</span>}
    </button>
    <div className="status-cell"><span className="task-status">{status}</span></div>
    <div className="task-ledger">
      {onBook && <IconButton icon={ReceiptText} label={`${expense ? '追加支出' : '记一笔'}：${task.title}`} onClick={onBook} />}
    </div>
  </article>
}

function Schedule({ date, today, chooseDate, openCalendar, tasks, edit, wait }: {
  date: string; today: string; chooseDate: (next: string) => void; openCalendar: () => void
  tasks?: Task[]; edit: (task: Task) => void; wait: ReturnType<typeof useWait>
}) {
  const first = offsetDay(date, -((parseDay(date).getDay() + 6) % 7))
  const previous = offsetDay(date, -1)
  const following = offsetDay(date, 1)
  const days = weekdays.map((name, index) => ({ name, key: offsetDay(first, index) }))
  const pending = tasks?.filter((task) => !task.completed)
  return <section className="panel schedule enter">
    <PanelHeading title={<><CalendarDays size={16} />日历</>}>
      <div className="head-tools">
        <IconButton icon={ChevronLeft} label={previous === today ? '今天' : '前一天'}
          onClick={() => chooseDate(previous)} disabled={date === '1000-01-01'} />
        <IconButton icon={ChevronRight} label={date === today ? '明天' : '后一天'}
          onClick={() => chooseDate(following)} disabled={date === '9999-12-31'} />
        <IconButton icon={CalendarDays} label="展开月历" onClick={openCalendar} />
      </div>
    </PanelHeading>
    <div className="week-strip">{days.map(({ key, name }) => <button key={key} aria-label={dayLabel(key, true)}
      aria-pressed={date === key} aria-current={today === key ? 'date' : undefined} disabled={key.length !== 10}
      onClick={() => chooseDate(key)}><span>周{name}</span><strong>{parseDay(key).getDate()}</strong></button>)}</div>
    <div className="events">
      {wait.waiting ? <Skeleton kind="events" visible={wait.visible} /> : pending?.map((item) => <button className="event" key={item.id} title={item.title} onClick={() => edit(item)}>
        <span>{item.title}</span>
        <small>{item.startTime ? item.startTime.slice(0, 5) : '未定时间'}{item.location && ` · ${item.location}`}</small>
      </button>)}
      {!wait.waiting && pending?.length === 0 && <p className="muted">{tasks?.length ? '所有任务已完成' : '当天暂无待办'}</p>}
    </div>
  </section>
}

function DailyCost({ date, tasks, expenses, book, wait }: {
  date: string; tasks?: Task[]; expenses: Map<number, TaskExpense>; book?: (task: Task) => void; wait: ReturnType<typeof useWait>
}) {
  const priced = tasks?.filter((task) => task.estimatedCost !== null || expenses.has(task.id))
  return <section className="panel daily-cost enter">
    <PanelHeading title={<><Wallet size={16} />任务费用</>}>
      {book && <Link className="button button--secondary" to={`/budgets?month=${date.slice(0, 7)}`}>
        <Wallet size={15} />月度预算
      </Link>}
    </PanelHeading>
    {wait.waiting ? <Skeleton kind="costs" visible={wait.visible} /> : priced?.map((task) => {
      const expense = expenses.get(task.id)
      return <div className="cost-item" key={task.id}>
        <span className="cost-icon"><ReceiptText size={17} /></span>
        <div><strong title={task.title}>{task.title}</strong>
          {task.estimatedCost !== null && task.currency && <small>预计 {money(task.estimatedCost, task.currency)}</small>}
        </div>
        {expense ? <Link className="detail-link" to={taskTransactions(task.id)}>
          {expense.transactionCount} 笔 · {money(expense.actualCost, expense.currency)}<ChevronRight size={14} />
        </Link> : book && <Button kind="ghost" aria-label={`记录支出：${task.title}`} onClick={() => book(task)}><Plus size={14} /> 记支出</Button>}
      </div>
    })}
    {!wait.waiting && priced?.length === 0 && <Empty icon={Wallet} title="暂无费用安排" detail="为任务填写预计花费后，可以在这里记录实际支出。" />}
  </section>
}

function QuickAdd({ date, onAdded, close }: { date: string; onAdded: () => void; close: () => void }) {
  const { api } = useWorkspace()
  const query = useQueryClient()
  const [title, setTitle] = useState('')
  const [key] = useState(requestId)
  const save = useAction({
    mutationFn: (name: string) => api.saveTask({ title: name, plannedDate: date, startTime: null,
      location: null, estimatedCost: null, currency: null }, undefined, key),
    refresh: () => query.invalidateQueries({ queryKey: ['plan', date] }),
  })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (title.trim() && !save.isPending) save.mutate(title.trim(), { onSuccess: onAdded })
  }

  return <>
    <form className="quick-add panel enter" onSubmit={submit}>
      <Plus size={19} aria-hidden="true" />
      <input autoFocus onKeyDown={(event) => { if (event.key === 'Escape' && !save.isPending) close() }}
        aria-label="快速添加任务" placeholder="记下一件要做的事" maxLength={120} required
        readOnly={save.isPending} value={title} onChange={(event) => setTitle(event.target.value)} />
      <Button type="submit" kind="secondary" disabled={!title.trim() || save.isPending} spinning={save.spinning}>
        <CornerDownLeft size={15} /> 添加
      </Button>
      <IconButton icon={X} label="关闭快速添加" disabled={save.isPending} onClick={close} />
    </form>
    <Feedback error={save.error} />
  </>
}
