import { useState, type FormEvent } from 'react'
import { useAction } from '../lib/feedback'
import { ArrowRight, Mail } from 'lucide-react'
import { authApi } from '../lib/api'
import { useWorkspace } from '../lib/workspace'
import { Button, Feedback, Field, Modal } from './ui'

export function LoginModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { connect } = useWorkspace()
  const [email, setEmail] = useState('')
  const [code, setCode] = useState('')
  const [sentFor, setSentFor] = useState('')
  const send = useAction({ mutationFn: authApi.sendCode, onSuccess: (_, address) => setSentFor(address) })
  const login = useAction({ mutationFn: () => authApi.login(email.trim(), code.trim()), onSuccess: (session) => {
    connect(session)
    setCode('')
    setSentFor('')
    onClose()
  } })
  const busy = send.isPending || login.isPending
  const sent = sentFor === email.trim() && sentFor !== ''

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    login.reset()
    if (sent) login.mutate()
    else send.mutate(email.trim())
  }

  return <Modal title="登录 LedgerPlan" description="使用邮箱验证码，进入你的个人工作区。" open={open} onClose={onClose} busy={busy}>
    <form className="form" onSubmit={submit}>
      <Field label="邮箱"><input required readOnly={busy} type="email" value={email} onChange={(event) => {
        setEmail(event.target.value); setCode(''); send.reset(); login.reset()
      }} placeholder="name@example.com" autoComplete="email" maxLength={128} /></Field>
      {sent && <Field label="验证码"><input required readOnly={busy} autoFocus inputMode="numeric" pattern="[0-9]{6}" maxLength={6}
        value={code} onChange={(event) => setCode(event.target.value)} autoComplete="one-time-code" placeholder="输入 6 位验证码" /></Field>}
      <Feedback error={login.error || send.error} />
      <div className="form-actions">
        {sent && <Button kind="ghost" disabled={busy} spinning={send.spinning} onClick={() => send.mutate(email.trim())}>重新发送</Button>}
        <Button type="submit" disabled={busy} spinning={sent ? login.spinning : send.spinning}>
          {sent ? <ArrowRight size={17} /> : <Mail size={17} />}
          {sent ? '登录' : '发送验证码'}
        </Button>
      </div>
    </form>
  </Modal>
}
