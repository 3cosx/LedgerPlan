import { useState, type FormEvent } from 'react'
import { skipToken, useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowDownLeft, ArrowLeftRight, ArrowUpRight, CalendarDays, Trash2, Wallet } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Button, Empty, Feedback, Field, Skeleton, Modal } from './ui'
import type { Account, Category, Ledger, Task, Transaction, TransactionDetails } from '../lib/api'
import { money, timeInputValue } from '../lib/format'
import { useAction, useWait } from '../lib/feedback'
import { outcomeUnknown, requestId, transactionDraft } from '../lib/submission'
import { useWorkspace } from '../lib/workspace'

export const transactionTypes = [
  { key: 2, label: '支出', icon: ArrowUpRight, tone: 'rose' },
  { key: 1, label: '收入', icon: ArrowDownLeft, tone: 'green' },
  { key: 3, label: '转账', icon: ArrowLeftRight, tone: 'blue' },
]

interface EditorProps {
  row?: Transaction
  fromTask?: Task
  open: boolean
  close: () => void
  onSaved?: (amount: string, taskId?: number | null) => void
}

export function TransactionEditor(props: EditorProps) {
  const { api } = useWorkspace()
  const ledger = useQuery({ queryKey: ['ledger'], queryFn: ({ signal }) => api.getLedger(signal), enabled: props.open })
  const id = ledger.data?.id
  const accounts = useQuery({ queryKey: ['accounts', id], enabled: props.open && id !== undefined,
    queryFn: id === undefined ? skipToken : ({ signal }) => api.getAccounts(id, signal) })
  const categories = useQuery({ queryKey: ['categories', id], enabled: props.open && id !== undefined,
    queryFn: id === undefined ? skipToken : ({ signal }) => api.getCategories(id, signal) })
  const error = ledger.error || accounts.error || categories.error
  const active = accounts.data?.filter((account) => !account.archived)
  const wait = useWait(props.open && !error && (ledger.isPending || accounts.isPending || categories.isPending))
  function retry() {
    if (ledger.error) void ledger.refetch()
    if (accounts.error) void accounts.refetch()
    if (categories.error) void categories.refetch()
  }
  if (!wait.waiting && ledger.data && active && categories.data) {
    return <TransactionForm {...props} ledger={ledger.data} accounts={active} categories={categories.data} />
  }
  return <Modal title="记一笔" description="选择用于记账的资金账户。" open={props.open} onClose={props.close}>
    {wait.waiting ? <Skeleton kind="form" visible={wait.visible} /> :
      <Feedback error={error} retry={retry} />}
  </Modal>
}

function TransactionForm({ row, fromTask, ledger, accounts, categories, open, close, onSaved }: EditorProps & {
  ledger: Ledger; accounts: Account[]; categories: Category[];
}) {
  const { api, session } = useWorkspace()
  const draft = session && !row ? transactionDraft(session.userId, ledger.id) : null
  const [unconfirmed, setUnconfirmed] = useState(() => draft?.read())
  const [key] = useState(() => unconfirmed?.requestId ?? requestId())
  const [createdAt] = useState(() => timeInputValue())
  const cache = useQueryClient()
  const [type, setType] = useState(row?.type ?? 2)
  const [deleting, setDeleting] = useState(false)
  const refresh = () => Promise.all(['ledger', 'accounts', 'transactions', 'budgets', 'plan']
    .map((key) => cache.invalidateQueries({ queryKey: [key] })))
  const save = useAction({ refresh, mutationFn: async (details: TransactionDetails) => {
    if (details.type === 3 && details.sourceAccountId === details.destinationAccountId) throw new Error('请选择两个不同的账户。')
    draft?.save({ requestId: key, details })
    await api.saveTransaction(ledger.id, details, row?.id, key)
    draft?.clear(key)
  }, onError: (error, details) => {
    if (draft && outcomeUnknown(error)) setUnconfirmed({ requestId: key, details })
    else {
      draft?.clear(key)
      setUnconfirmed(undefined)
    }
  }, onSuccess: (_, details) => {
    close()
    onSaved?.(money(details.amount, ledger.currency), details.planTaskId)
  } })
  const remove = useAction({ mutationFn: (id: number) => api.deleteTransaction(id), refresh, onSuccess: close })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const values = new FormData(event.currentTarget)
    if (save.isPending || remove.isPending) return
    save.mutate({ type, planTaskId: fromTask?.id, amount: Number(values.get('amount')), remark: String(values.get('remark')).trim(),
      transactionTime: String(values.get('date')), categoryId: type === 3 ? null : Number(values.get('category')),
      sourceAccountId: type === 1 ? null : Number(values.get('source')),
      destinationAccountId: type === 2 ? null : Number(values.get('destination')) })
  }

  const currencyMismatch = fromTask?.currency != null && fromTask.currency !== ledger.currency
  const suggestedAmount = fromTask && !currencyMismatch && fromTask.estimatedCost ? fromTask.estimatedCost : undefined
  const pending = save.isPending || remove.isPending
  if (unconfirmed) {
    const { details } = unconfirmed
    const type = transactionTypes.find((item) => item.key === details.type)
    return <Modal title="有一笔流水待确认" description="上次提交没有收到明确结果。重试会使用原请求号，已入账的流水不会重复创建。"
      open={open} busy={pending} onClose={close}>
      <div className="form">
        <div className="expense-source"><strong>{type?.label} {money(details.amount, ledger.currency)}</strong>
          <time>{details.transactionTime.replace('T', ' ')}</time>
          {details.remark && <span>{details.remark}</span>}
        </div>
        <Feedback error={save.error} />
        <Link className="detail-link" to="/transactions" onClick={close}>去流水页核对</Link>
        <div className="form-actions">
          <Button kind="secondary" disabled={pending} onClick={() => { draft?.clear(key); close() }}>已核对，关闭</Button>
          <Button disabled={pending} spinning={save.spinning} onClick={() => save.mutate(details)}>用原请求重试</Button>
        </div>
      </div>
    </Modal>
  }
  if (!row && accounts.length === 0) {
    return <Modal title="记一笔" description="选择用于记账的资金账户。" open={open} onClose={close}>
      <Empty icon={Wallet} title="请先添加或启用一个账户" action={
        <Link className="button button--primary" to="/accounts" onClick={close}>管理账户</Link>} />
    </Modal>
  }
  return <Modal title={row ? '编辑流水' : fromTask ? '记录实际支出' : '记一笔'} open={open} onClose={close} busy={pending}
    description={fromTask ? '确认实际支付的金额和时间，计划中的预计花费单独保留。' : '记录收入、支出或账户转账。'}>
    <form className="form" onSubmit={submit}>
      <fieldset className="form" disabled={pending}>
        {fromTask ? <div className="expense-source">
          <CalendarDays size={17} /><span>{fromTask.title}</span>
          {fromTask.estimatedCost !== null && fromTask.currency && <strong>预计 {money(fromTask.estimatedCost, fromTask.currency)}</strong>}
        </div> : <div className="segments segments--wide" aria-label="选择交易类型">{transactionTypes.map((item) => <button type="button" key={item.key}
          aria-pressed={type === item.key} disabled={row?.planTaskId != null ? item.key !== 2 : item.key === 3 && accounts.length < 2 && type !== 3}
          onClick={() => setType(item.key)}>{item.label}</button>)}</div>}
        {currencyMismatch && <p className="currency-note">请按实际扣款填写 {ledger.currency} 金额。</p>}
        <div className="form-grid">
          <Field label={`金额（${ledger.currency}）`}><input name="amount" type="number" min="0.01" step="0.01" inputMode="decimal"
            required defaultValue={row?.amount ?? suggestedAmount} placeholder="0.00" /></Field>
          <Field label="交易时间"><input name="date" type="datetime-local" required defaultValue={row ? row.transactionTime.slice(0, 16) : createdAt} /></Field>
        </div>
        <div className="form-grid" key={type}>
          {type !== 1 && <AccountSelect label={type === 3 ? '转出账户' : '付款账户'} name="source" defaultId={row?.sourceAccountId} accounts={accounts} />}
          {type !== 2 && <AccountSelect label={type === 3 ? '转入账户' : '收款账户'} name="destination" defaultId={row?.destinationAccountId} accounts={accounts} />}
          {type !== 3 && <Field label="分类"><select name="category" required defaultValue={row?.type === type ? row.categoryId ?? '' : ''}>
            <option disabled value="">选择分类</option>{categories.filter((item) => item.type === type).map((item) =>
              <option key={item.id} value={item.id}>{item.parentId ? '　' : ''}{item.categoryName}</option>)}</select></Field>}
        </div>
        <Field label="备注"><input name="remark" maxLength={500} defaultValue={row?.remark ?? fromTask?.title} placeholder="例如：工作日午餐" /></Field>
      </fieldset>
      <Feedback error={save.error || remove.error} />
      <div className="form-actions">
        {row && <Button kind="danger" className="push-left" disabled={pending} spinning={remove.spinning}
          onClick={() => deleting ? remove.mutate(row.id) : setDeleting(true)}><Trash2 size={16} /> {deleting ? '确认删除' : '删除'}</Button>}
        <Button kind="secondary" disabled={pending} onClick={close}>取消</Button>
        <Button type="submit" disabled={pending} spinning={save.spinning}>{fromTask ? '确认记账' : '保存流水'}</Button>
      </div>
    </form>
  </Modal>
}

function AccountSelect({ label, name, defaultId, accounts }: { label: string; name: string; defaultId?: number | null; accounts: Account[] }) {
  const value = accounts.find((account) => account.id === defaultId)?.id
  return <Field label={label}><select name={name} defaultValue={value ?? ''} required><option value="" disabled>选择账户</option>
    {accounts.map((account) => <option key={account.id} value={account.id}>{account.accountName}</option>)}</select></Field>
}
