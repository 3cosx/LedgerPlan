import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { ArrowDownLeft, ArrowUpRight, Pencil, Plus, ReceiptText, Search, Wallet, X } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import { TransactionEditor, transactionTypes } from '../components/TransactionEditor'
import { Button, Empty, Feedback, IconButton, Skeleton, PageHeading, PanelHeading } from '../components/ui'
import type { Ledger, Transaction, TransactionFilter } from '../lib/api'
import { money } from '../lib/format'
import { useEditor } from '../lib/useEditor'
import { useWait } from '../lib/feedback'
import { useWorkspace } from '../lib/workspace'

function readFilter(params: URLSearchParams) {
  const filter: TransactionFilter = {}
  for (const name of ['accountId', 'categoryId', 'type', 'planTaskId'] as const) {
    const id = Number(params.get(name))
    if (Number.isSafeInteger(id) && id > 0) filter[name] = id
  }
  const keyword = params.get('keyword')
  if (keyword) filter.keyword = keyword
  const month = params.get('month')
  if (month && /^[1-9]\d{3}-(0[1-9]|1[0-2])$/.test(month)) {
    const [year, number] = month.split('-').map(Number)
    const last = new Date(year, number, 0).getDate()
    filter.startTime = `${month}-01T00:00:00`
    filter.endTime = `${month}-${last}T23:59:59`
  }
  return filter
}

export function Transactions({ ledger }: { ledger: Ledger }) {
  const { api } = useWorkspace()
  const [params, setParams] = useSearchParams()
  const filter = readFilter(params)
  const editor = useEditor<Transaction>()

  function changeFilter(key: string, value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    if (key === 'type') next.delete('categoryId')
    setParams(next, { replace: true })
  }

  const accountQuery = useQuery({ queryKey: ['accounts', ledger.id], queryFn: ({ signal }) => api.getAccounts(ledger.id, signal) })
  const categoryQuery = useQuery({ queryKey: ['categories', ledger.id], queryFn: ({ signal }) => api.getCategories(ledger.id, signal) })
  const transactions = useInfiniteQuery({
    queryKey: ['transactions', ledger.id, filter],
    initialPageParam: {} as TransactionFilter,
    queryFn: ({ pageParam, signal }) => api.getTransactions(ledger.id, { ...filter, ...pageParam }, signal),
    getNextPageParam(lastPage): TransactionFilter | undefined {
      const last = lastPage.items.at(-1)
      if (lastPage.hasMore && last) return { lastTransactionTime: last.transactionTime, lastTransactionId: last.id }
    },
  })
  const wait = useWait(transactions.isPending || accountQuery.isPending || categoryQuery.isPending)
  const more = useWait(transactions.isFetchingNextPage)
  const accounts = accountQuery.data ?? []
  const active = accounts.filter((account) => !account.archived)
  const categories = categoryQuery.data ?? []
  const rows = transactions.data?.pages.flatMap((page) => page.items) ?? []
  const accountName = (id: number | null) => accounts.find((account) => account.id === id)?.accountName
  const categoryName = categories.find((item) => item.id === filter.categoryId)?.categoryName

  return <>
    <PageHeading title="交易流水" subline={ledger.ledgerName} action={<Button onClick={() => editor.edit()}><Plus size={19} /> 记一笔</Button>} />
    <div className="overview-grid ledger-metrics enter">
      <div className="panel metric"><span className="small-icon small-icon--green"><ArrowDownLeft size={20} /></span>
        <div><span className="metric-label">累计收入</span><strong>{money(ledger.totalInAmount, ledger.currency)}</strong></div></div>
      <div className="panel metric"><span className="small-icon small-icon--rose"><ArrowUpRight size={20} /></span>
        <div><span className="metric-label">累计支出</span><strong>{money(ledger.totalOutAmount, ledger.currency)}</strong></div></div>
      <div className="panel metric"><span className="small-icon small-icon--blue"><Wallet size={20} /></span>
        <div><span className="metric-label">当前余额</span><strong>{money(ledger.totalInAmount - ledger.totalOutAmount, ledger.currency)}</strong></div></div>
    </div>
    <section className="panel transaction-panel enter">
      <PanelHeading title="流水记录">
        {params.size > 0 && <Button kind="ghost" onClick={() => setParams({}, { replace: true })}>清除筛选</Button>}
      </PanelHeading>
      <div className="transaction-filters">
        <form key={params.toString()} className="search" onSubmit={(event) => {
          event.preventDefault()
          changeFilter('keyword', String(new FormData(event.currentTarget).get('keyword')).trim())
        }}>
          <input aria-label="搜索流水备注" name="keyword" defaultValue={filter.keyword} maxLength={50} placeholder="搜索备注" />
          <IconButton type="submit" icon={Search} label="搜索" />
        </form>
        <select aria-label="筛选交易类型" value={filter.type ?? ''} onChange={(event) => changeFilter('type', event.target.value)}>
          <option value="">全部类型</option>{transactionTypes.map((type) => <option value={type.key} key={type.key}>{type.label}</option>)}
        </select>
        <select aria-label="筛选账户" value={filter.accountId ?? ''} onChange={(event) => changeFilter('accountId', event.target.value)}>
          <option value="">全部账户</option>{accounts.map((account) => <option key={account.id} value={account.id}>{account.accountName}</option>)}
        </select>
        <input aria-label="筛选交易月份" type="month" value={filter.startTime?.slice(0, 7) ?? ''}
          onChange={(event) => changeFilter('month', event.target.value)} />
        {filter.planTaskId && <Button kind="ghost" className="category-filter" onClick={() => changeFilter('planTaskId', '')}>
          关联任务支出 <X size={14} /></Button>}
        {filter.categoryId && <Button kind="ghost" className="category-filter" onClick={() => changeFilter('categoryId', '')}>
          {categoryName ?? `分类 ${filter.categoryId}`} <X size={14} /></Button>}
      </div>
      {wait.waiting ? <Skeleton kind="table" visible={wait.visible} /> :
        <Feedback error={accountQuery.error || categoryQuery.error || (!transactions.isFetchNextPageError && transactions.error)}
          retry={() => {
            if (transactions.error) void transactions.refetch()
            if (categoryQuery.error) void categoryQuery.refetch()
            if (accountQuery.error) void accountQuery.refetch()
          }} />}
      {!wait.waiting && transactions.data && !rows.length && <Empty icon={ReceiptText} title="没有符合条件的流水"
        detail={active.length ? undefined : '先添加资金账户，即可记录收入、支出和转账。'}
        action={!active.length ? <Link className="button button--secondary" to="/accounts">管理账户</Link> : undefined} />}
      {!wait.waiting && !!rows.length && <table className="transaction-table"><thead><tr>
        <th>交易</th><th>账户</th><th>时间</th><th className="numeric">金额</th><th><span className="sr-only">操作</span></th>
      </tr></thead><tbody>{rows.map((row) => {
        const type = transactionTypes.find((option) => option.key === row.type)
        if (!type) throw new Error('未知交易类型')
        const Icon = type.icon
        const category = categories.find((option) => option.id === row.categoryId)
        const account = [accountName(row.sourceAccountId), accountName(row.destinationAccountId)].filter(Boolean).join(' → ')
        return <tr key={row.id} className="enter">
          <td><div className="transaction-name"><span className={`small-icon small-icon--${type.tone}`}><Icon size={17} /></span>
            <div><strong>{row.remark || category?.categoryName || type.label}</strong>
              <small>{row.remark && category ? category.categoryName : type.label}{row.planTaskId != null && ' · 任务支出'}</small>
              <small className="mobile-transaction-info">{row.transactionTime.slice(0, 10)} · {account}</small>
            </div>
          </div></td>
          <td>{account}</td><td><time dateTime={row.transactionTime}>{row.transactionTime.slice(0, 10)}</time></td>
          <td className={`numeric transaction-amount ${row.type === 1 ? 'positive' : ''}`}>
            {row.type === 1 ? '+' : row.type === 2 ? '−' : ''}{money(row.amount, ledger.currency)}</td>
          <td><IconButton icon={Pencil} label={`编辑流水 ${row.remark || type.label}`} onClick={() => editor.edit(row)} /></td>
        </tr>
      })}</tbody></table>}
      {!wait.waiting && transactions.isFetchNextPageError &&
        <Feedback error={transactions.error} retry={() => void transactions.fetchNextPage()} />}
      {!wait.waiting && !transactions.isFetchNextPageError && (transactions.hasNextPage || more.waiting) &&
        <div className="load-more"><Button kind="secondary" disabled={more.waiting} spinning={more.visible}
          onClick={() => void transactions.fetchNextPage({ cancelRefetch: false })}>加载更多</Button></div>}
    </section>
    {editor.version > 0 && <TransactionEditor key={editor.version} row={editor.value} open={editor.open} close={editor.close} />}
  </>
}
