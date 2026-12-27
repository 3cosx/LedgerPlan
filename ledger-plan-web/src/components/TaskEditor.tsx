import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { ChevronLeft, ChevronRight, Trash2 } from 'lucide-react'
import { Button, Feedback, Field, IconButton, Modal } from './ui'
import type { Task, TaskDetails } from '../lib/api'
import { dateKey, dayLabel, offsetDay, parseDay } from '../lib/format'
import { useAction } from '../lib/feedback'
import { requestId } from '../lib/submission'
import { useWorkspace } from '../lib/workspace'

export const weekdays = ['一', '二', '三', '四', '五', '六', '日']

export function Calendar({ selected, today, onSelect }: {
  selected: string; today: string; onSelect: (date: string) => void;
}) {
  const [month, setMonth] = useState(selected.slice(0, 7))
  const [year, number] = month.split('-').map(Number)
  const first = new Date(year, number - 1, 1, 12)
  const offset = (first.getDay() + 6) % 7
  const days = new Date(year, number, 0, 12).getDate()
  const start = offsetDay(dateKey(first), -offset)
  const cells = Array.from({ length: Math.ceil((offset + days) / 7) * 7 }, (_, index) => offsetDay(start, index))

  function changeMonth(amount: number) {
    const next = dateKey(new Date(year, number - 1 + amount, 1, 12)).slice(0, 7)
    setMonth(next)
  }

  return <section className="calendar" aria-label="日历">
    <div className="calendar-nav"><strong>{year}年 {number}月</strong><div>
      {(today !== selected || !today.startsWith(month)) &&
        <Button kind="ghost" onClick={() => onSelect(today)}>今天</Button>}
      <IconButton icon={ChevronLeft} label="上个月" disabled={month === '1000-01'} onClick={() => changeMonth(-1)} />
      <IconButton icon={ChevronRight} label="下个月" disabled={month === '9999-12'} onClick={() => changeMonth(1)} />
    </div></div>
    <div className="calendar-grid">
      {weekdays.map((weekday) => <span key={weekday} className="weekday">{weekday}</span>)}
      {cells.map((key) => <button type="button" key={key} disabled={key.length !== 10} aria-pressed={key === selected} aria-label={dayLabel(key, true)}
        aria-current={key === today ? 'date' : undefined}
        className={`calendar-day ${key.startsWith(month) ? '' : 'calendar-day--outside'}`}
        onClick={() => onSelect(key)}>{parseDay(key).getDate()}</button>)}
    </div>
  </section>
}

export interface TaskDraft {
  date: string
  task?: Task
  time?: string
}

export function TaskEditor({ date, task, time, open, close, created }: TaskDraft & {
  open: boolean; close: () => void; created: (date: string) => void;
}) {
  const { api } = useWorkspace()
  const query = useQueryClient()
  const [deleting, setDeleting] = useState(false)
  const [key] = useState(requestId)
  const refresh = () => query.invalidateQueries({ queryKey: ['plan'] })
  const save = useAction({ mutationFn: (details: TaskDetails) => api.saveTask(details, task?.id, key), refresh, onSuccess: (record) => {
    close()
    if (!task) created(record.plannedDate)
  } })
  const remove = useAction({ mutationFn: (id: number) => api.deleteTask(id), refresh, onSuccess: close })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const data = new FormData(event.currentTarget)
    const estimate = String(data.get('cost')).trim()
    const cost = estimate === '' ? null : Number(estimate)
    save.mutate({ title: String(data.get('title')).trim(), plannedDate: String(data.get('date')),
      startTime: String(data.get('time')) || null, location: String(data.get('location')).trim() || null,
      estimatedCost: cost, currency: cost === null ? null : String(data.get('currency')).trim().toUpperCase(),
    })
  }

  const busy = save.isPending || remove.isPending
  return <Modal title={task ? '编辑任务' : '新建任务'} description="时间、地点和预计花费均可选填。" open={open} onClose={close} busy={busy}>
    <form className="form" onSubmit={submit}>
      <Field label="任务名称"><input name="title" placeholder="例如：下班后买食材" defaultValue={task?.title} required pattern=".*\S.*" maxLength={120} autoFocus /></Field>
      <div className="form-grid">
        <Field label="计划日期"><input name="date" type="date" min="1000-01-01" max="9999-12-31" required defaultValue={task?.plannedDate ?? date} /></Field>
        <Field label="开始时间"><input name="time" type="time" defaultValue={task?.startTime?.slice(0, 5) ?? time} /></Field>
      </div>
      <Field label="地点"><input name="location" placeholder="例如：社区超市" defaultValue={task?.location ?? undefined} maxLength={255} /></Field>
      <div className="form-grid form-grid--money">
        <Field label="预计花费"><input name="cost" type="number" min="0" step="0.01" inputMode="decimal"
          placeholder="0.00" defaultValue={task?.estimatedCost ?? undefined} /></Field>
        <Field label="币种"><input name="currency" maxLength={3} pattern="[a-zA-Z]{3}" defaultValue={task?.currency ?? 'CNY'} required /></Field>
      </div>
      {deleting && <p className="currency-note">删除任务后，已记入账本的流水仍然保留。</p>}
      <Feedback error={save.error || remove.error} />
      <div className="form-actions">
        {task && <Button className="push-left" kind="danger" disabled={busy} spinning={remove.spinning}
          onClick={() => deleting ? remove.mutate(task.id) : setDeleting(true)}><Trash2 size={16} /> {deleting ? '确认删除' : '删除'}</Button>}
        <Button kind="secondary" onClick={close} disabled={busy}>取消</Button>
        <Button type="submit" disabled={busy} spinning={save.spinning}>保存任务</Button>
      </div>
    </form>
  </Modal>
}
