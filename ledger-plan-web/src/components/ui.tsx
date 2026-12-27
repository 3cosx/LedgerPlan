import * as Dialog from '@radix-ui/react-dialog'
import { AlertCircle, LoaderCircle, X, type LucideIcon } from 'lucide-react'
import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { errorMessage } from '../lib/format'

export function Button({ children, kind = 'primary', className = '', type = 'button', spinning, disabled, ...props }:
  ButtonHTMLAttributes<HTMLButtonElement> & { kind?: 'primary' | 'secondary' | 'danger' | 'ghost'; spinning?: boolean }) {
  return <button type={type} className={`button button--${kind} ${className}`} disabled={disabled || spinning}
    aria-busy={spinning || undefined} {...props}>
    <span className="button-label">{children}
      {spinning && <LoaderCircle aria-hidden="true" className="button-spinner spin" size={15} />}
    </span>
  </button>
}

export function IconButton({ icon: Icon, label, ...props }: ButtonHTMLAttributes<HTMLButtonElement> & {
  icon: LucideIcon; label: string;
}) {
  return <button className="icon-button" type="button" title={label} aria-label={label} {...props}>
    <Icon size={17} aria-hidden="true" />
  </button>
}

export function PageHeading({ title, subline, action }: { title: string; subline: string; action?: ReactNode }) {
  return <div className="page-heading enter">
    <div><p>{subline}</p><h1>{title}</h1></div>
    {action}
  </div>
}

export function PanelHeading({ title, children }: { title: ReactNode; children?: ReactNode }) {
  return <div className="panel-heading"><h2>{title}</h2>{children}</div>
}

export function Modal({ title, description, open, onClose, busy, children }: {
  title: string; description: string; open: boolean; onClose: () => void; busy?: boolean; children: ReactNode;
}) {
  return <Dialog.Root open={open} onOpenChange={(next) => { if (!next && !busy) onClose() }}>
    <Dialog.Portal>
      <Dialog.Overlay className="dialog-overlay" />
      <Dialog.Content className="dialog-content">
        <div className="dialog-heading">
          <div><Dialog.Title>{title}</Dialog.Title><Dialog.Description>{description}</Dialog.Description></div>
          <Dialog.Close asChild><IconButton icon={X} label="关闭" disabled={busy} /></Dialog.Close>
        </div>
        {children}
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>
}

export function Field({ label, children }: { label: string; children: ReactNode }) {
  return <label className="field"><span>{label}</span>{children}</label>
}

export function Feedback({ error, retry }: { error: unknown; retry?: () => void }) {
  return error ? <div className="feedback" role="alert"><AlertCircle size={17} /><span>{errorMessage(error)}</span>
    {retry && <Button kind="ghost" onClick={retry}>重试</Button>}
  </div> : null
}

export function Empty({ icon: Icon, title, detail, action }: { icon: LucideIcon; title: string; detail?: string; action?: ReactNode }) {
  return <div className="empty enter">
    <div className="empty-icon"><Icon size={23} /></div>
    <strong>{title}</strong>{detail && <p>{detail}</p>}{action}
  </div>
}

export function Skeleton({ kind, visible }: {
  kind: 'agenda' | 'cards' | 'table' | 'metrics' | 'form' | 'events' | 'costs'; visible: boolean;
}) {
  const rows = { agenda: 4, cards: 3, table: 5, metrics: 3, form: 4, events: 3, costs: 4 }
  return <div className={`skeleton skeleton--${kind}`} aria-hidden={!visible || kind === 'events' || kind === 'costs'} role="status" data-visible={visible}>
    <span className="sr-only">正在加载</span>
    {Array.from({ length: rows[kind] }, (_, index) =>
      <div className="skeleton-row" aria-hidden="true" key={index}><i /><i /><i /></div>)}
  </div>
}

