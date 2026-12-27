import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Archive, ArrowUpRight, Banknote, CreditCard, Landmark, Pencil, Plus, Smartphone, Wallet, WalletCards } from 'lucide-react'
import { Button, Empty, Feedback, Field, IconButton, Skeleton, Modal, PageHeading, PanelHeading } from '../components/ui'
import type { Account, Ledger } from '../lib/api'
import { money } from '../lib/format'
import { useEditor } from '../lib/useEditor'
import { useAction, useWait } from '../lib/feedback'
import { requestId } from '../lib/submission'
import { useWorkspace } from '../lib/workspace'

export const accountTypes = [
  { key: 1, label: '现金', icon: Banknote }, { key: 2, label: '储蓄卡', icon: Landmark },
  { key: 3, label: '信用卡', icon: CreditCard }, { key: 4, label: '支付宝', icon: Smartphone },
  { key: 5, label: '微信', icon: WalletCards },
]

export function Accounts({ ledger }: { ledger: Ledger }) {
  const { api } = useWorkspace()
  const accounts = useQuery({ queryKey: ['accounts', ledger.id], queryFn: ({ signal }) => api.getAccounts(ledger.id, signal) })
  const editor = useEditor<Account>()
  const wait = useWait(accounts.isPending)
  const rows = accounts.data ?? []
  const activeCount = rows.filter((account) => !account.archived).length
  return <>
    <PageHeading title="资金账户" subline={ledger.ledgerName} action={<Button onClick={() => editor.edit()}><Plus size={19} /> 新建账户</Button>} />
    <div className="panel accounts-summary enter">
      <span className="small-icon small-icon--blue"><Wallet size={22} /></span>
      <div><span className="muted">账本余额</span><strong>{money(ledger.totalInAmount - ledger.totalOutAmount, ledger.currency)}</strong></div>
      <div className="accounts-count"><span className="muted">使用中的账户</span><strong>{accounts.data && !wait.waiting ? activeCount : null}</strong></div>
    </div>
    {wait.waiting ? <Skeleton kind="cards" visible={wait.visible} /> :
      <Feedback error={accounts.error} retry={() => void accounts.refetch()} />}
    {!wait.waiting && accounts.data && !rows.length && <section className="panel"><Empty icon={Wallet} title="添加你的第一个资金账户"
      detail="现金、银行卡和电子钱包都可以单独记账。" action={<Button kind="secondary" onClick={() => editor.edit()}>添加账户</Button>} /></section>}
    {!wait.waiting && !!rows.length && <div className="account-grid">
      {rows.map((account) => {
        const type = accountTypes.find((item) => item.key === account.type)
        const Icon = type?.icon ?? Wallet
        return <section className="panel account-card enter" key={account.id}>
          <div className="account-top"><span className="small-icon small-icon--blue"><Icon size={20} /></span>
            <IconButton icon={Pencil} label={`编辑 ${account.accountName}`} onClick={() => editor.edit(account)} /></div>
          <PanelHeading title={account.accountName} />
          <div className="account-caption"><span>{type?.label ?? '账户'}</span>{account.archived && <span className="state-tag"><Archive size={13} /> 已归档</span>}</div>
          <strong className="account-amount">{money(account.balance, ledger.currency)}</strong>
          <Link className="detail-link" to={`/transactions?accountId=${account.id}`} aria-label={`查看 ${account.accountName} 流水`}>
            查看流水 <ArrowUpRight size={15} />
          </Link>
        </section>
      })}
    </div>}
    {editor.version > 0 && <AccountEditor key={editor.version} account={editor.value} ledgerId={ledger.id}
      open={editor.open} close={editor.close} />}
  </>
}

export function AccountEditor({ account, ledgerId, open, close }: { account?: Account; ledgerId: number; open: boolean; close: () => void }) {
  const { api } = useWorkspace()
  const query = useQueryClient()
  const [key] = useState(requestId)
  const save = useAction({ mutationFn: async (data: FormData) => {
    const name = String(data.get('name')).trim()
    if (account) await api.updateAccount(ledgerId, account.id, name, data.get('archived') === 'on')
    else await api.addAccount(ledgerId, name, Number(data.get('type')), key)
  }, refresh: () => query.invalidateQueries({ queryKey: ['accounts', ledgerId] }), onSuccess: close })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    save.mutate(new FormData(event.currentTarget))
  }

  return <Modal title={account ? '编辑账户' : '新建账户'} description={account ? '管理账户名称和可用状态。' : '为一个资金来源建立单独账户。'} open={open} onClose={close} busy={save.isPending}>
    <form className="form" onSubmit={submit}>
      <Field label="账户名称"><input name="name" defaultValue={account?.accountName} maxLength={64} required pattern=".*\S.*" placeholder="例如：工资银行卡" /></Field>
      {account ? <label className="checkbox-field"><input type="checkbox" name="archived" defaultChecked={account.archived} />归档此账户</label>
        : <Field label="账户类型"><select name="type" defaultValue="2">{accountTypes.map((type) =>
          <option key={type.key} value={type.key}>{type.label}</option>)}</select></Field>}
      <Feedback error={save.error} />
      <div className="form-actions"><Button kind="secondary" disabled={save.isPending} onClick={close}>取消</Button>
        <Button type="submit" disabled={save.isPending} spinning={save.spinning}>保存账户</Button></div>
    </form>
  </Modal>
}
