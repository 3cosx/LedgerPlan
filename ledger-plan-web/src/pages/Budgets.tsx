import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowUpRight, ChartNoAxesCombined, Plus, Pencil, Settings2, Target, Trash2 } from 'lucide-react'
import { Button, Empty, Feedback, Field, IconButton, Skeleton, Modal, PageHeading, PanelHeading } from '../components/ui'
import type { Category, CategoryBudget, Ledger } from '../lib/api'
import { dateKey, money } from '../lib/format'
import { useEditor } from '../lib/useEditor'
import { useAction, useWait } from '../lib/feedback'
import { useWorkspace } from '../lib/workspace'

export function Budgets({ ledger }: { ledger: Ledger }) {
  const { api, canPlan } = useWorkspace()
  const [params, setParams] = useSearchParams()
  const selected = params.get('month')
  const month = selected && /^[1-9]\d{3}-(0[1-9]|1[0-2])$/.test(selected) ? selected : dateKey(new Date()).slice(0, 7)
  const editor = useEditor<CategoryBudget>()
  const budgets = useQuery({ queryKey: ['budgets', ledger.id, month], queryFn: ({ signal }) => api.getBudgets(ledger.id, month, signal), enabled: canPlan })
  const categories = useQuery({ queryKey: ['categories', ledger.id], queryFn: ({ signal }) => api.getCategories(ledger.id, signal), enabled: canPlan })
  const wait = useWait(canPlan && (budgets.isPending || categories.isPending))
  const ready = budgets.data && !wait.waiting
  const items = budgets.data ?? []
  const total = items.reduce((sum, item) => sum + Math.round(item.limitAmount * 100), 0) / 100
  const spent = items.reduce((sum, item) => sum + Math.round(item.spentAmount * 100), 0) / 100
  const allocated = new Set(items.map((item) => item.categoryId))
  const available = (categories.data ?? []).filter((item) => item.type === 2 && !allocated.has(item.id))
  return <>
    <PageHeading title="月度预算" subline={ledger.ledgerName} action={canPlan &&
      <Button onClick={() => editor.edit()} disabled={!ready || !available.length}><Plus size={18} /> 设置预算</Button>} />
    {!canPlan ? <section className="panel"><Empty icon={Settings2} title="当前账号没有预算权限" detail="查看预算需要日程权限。" /></section> : <>
      <div className="panel budget-summary enter">
        <span className="small-icon small-icon--violet"><Target size={23} /></span>
        <div><span className="muted">已分配预算</span><strong>{ready && money(total, ledger.currency)}</strong></div>
        <div><span className="muted">预算分类支出</span><strong>{ready && money(spent, ledger.currency)}</strong></div>
        <Field label="预算月份"><input aria-label="预算月份" type="month" value={month} onChange={(event) => { if (event.target.value) setParams({ month: event.target.value }, { replace: true }) }} /></Field>
      </div>
      {wait.waiting ? <Skeleton kind="cards" visible={wait.visible} /> :
        <Feedback error={budgets.error || categories.error} retry={() => {
          if (budgets.error) void budgets.refetch()
          if (categories.error) void categories.refetch()
        }} />}
      {ready && !items.length && <section className="panel"><Empty icon={ChartNoAxesCombined} title="本月还没有预算"
        action={<Button kind="secondary" onClick={() => editor.edit()} disabled={!ready || !available.length}>设置分类预算</Button>} /></section>}
      {ready && !!items.length && <div className="budget-grid">{items.map((item) => {
        const used = Math.min(item.spentAmount / item.limitAmount, 1)
        return <section className={`panel budget-card enter ${item.exceeded ? 'budget-card--exceeded' : ''}`} key={item.categoryId}>
          <PanelHeading title={item.categoryName}><IconButton icon={Pencil} label={`编辑 ${item.categoryName} 预算`}
            onClick={() => editor.edit(item)} /></PanelHeading>
          <div className="budget-amount"><strong>{money(item.spentAmount, ledger.currency)}</strong><span> / {money(item.limitAmount, ledger.currency)}</span></div>
          <div className="budget-progress" role="progressbar" aria-label={`${item.categoryName}预算使用比例`} aria-valuenow={Math.round(used * 100)}>
            <span style={{ transform: `scaleX(${used})` }} /></div>
          <div className="budget-foot">
            <p>{item.exceeded ? '已超出' : '剩余'} {money(Math.abs(item.remainingAmount), ledger.currency)}</p>
            <Link className="detail-link" aria-label={`查看 ${item.categoryName} 支出`}
              to={`/transactions?type=2&categoryId=${item.categoryId}&month=${month}`}>查看支出 <ArrowUpRight size={15} /></Link>
          </div>
        </section>
      })}</div>}
      {editor.version > 0 && <BudgetEditor key={editor.version} budget={editor.value} month={month} categories={available} ledger={ledger}
        open={editor.open} close={editor.close} />}
    </>}
  </>
}

function BudgetEditor({ budget, month, categories, ledger, open, close }: {
  budget?: CategoryBudget; month: string; categories: Category[]; ledger: Ledger; open: boolean; close: () => void;
}) {
  const { api } = useWorkspace()
  const query = useQueryClient()
  const [deleting, setDeleting] = useState(false)
  const refresh = () => query.invalidateQueries({ queryKey: ['budgets', ledger.id, month] })
  const save = useAction({ mutationFn: (data: FormData) => api.saveBudget(ledger.id, month,
    budget?.categoryId ?? Number(data.get('category')), Number(data.get('amount'))), refresh, onSuccess: close })
  const remove = useAction({ mutationFn: (id: number) => api.deleteBudget(ledger.id, month, id), refresh, onSuccess: close })

  const busy = save.isPending || remove.isPending
  function submit(event: FormEvent<HTMLFormElement>) { event.preventDefault(); save.mutate(new FormData(event.currentTarget)) }

  return <Modal title={budget ? '调整预算' : '设置预算'} description={`${month} 的分类支出限额。`} open={open} onClose={close} busy={busy}>
    <form className="form" onSubmit={submit}>
      {budget ? <Field label="支出分类"><input value={budget.categoryName} readOnly /></Field>
        : <Field label="支出分类"><select name="category" required defaultValue=""><option value="" disabled>选择分类</option>
          {categories.map((item) => <option key={item.id} value={item.id}>{item.categoryName}</option>)}</select></Field>}
      <Field label={`限额（${ledger.currency}）`}><input name="amount" type="number" min="0.01" step="0.01" required
        inputMode="decimal" defaultValue={budget?.limitAmount} placeholder="0.00" /></Field>
      <Feedback error={save.error || remove.error} />
      <div className="form-actions">
        {budget && <Button kind="danger" className="push-left" disabled={busy} spinning={remove.spinning}
          onClick={() => deleting ? remove.mutate(budget.categoryId) : setDeleting(true)}><Trash2 size={16} /> {deleting ? '确认移除' : '移除'}</Button>}
        <Button kind="secondary" disabled={busy} onClick={close}>取消</Button>
        <Button type="submit" disabled={busy} spinning={save.spinning}>保存预算</Button>
      </div>
    </form>
  </Modal>
}
