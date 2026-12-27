import { ApiError, type TransactionDetails } from './api'

export function requestId() {
  return Array.from(crypto.getRandomValues(new Uint8Array(16)), (byte) => byte.toString(16).padStart(2, '0')).join('')
}

export interface PendingTransaction {
  requestId: string
  details: TransactionDetails
}

// Only in-flight creates survive a refresh. Scope the draft to the signed-in user and ledger.
export function transactionDraft(userId: string, ledgerId: number) {
  const key = `ledgerplan-pending:${userId}:${ledgerId}`
  function read(): PendingTransaction | undefined {
    const value = sessionStorage.getItem(key)
    if (value) return JSON.parse(value) as PendingTransaction
  }
  return {
    read,
    save: (submission: PendingTransaction) => sessionStorage.setItem(key, JSON.stringify(submission)),
    clear: (id: string) => { if (read()?.requestId === id) sessionStorage.removeItem(key) },
  }
}

export function outcomeUnknown(error: unknown) {
  return error instanceof ApiError && (error.status === 0 || error.status === 408 || error.status >= 500)
}
