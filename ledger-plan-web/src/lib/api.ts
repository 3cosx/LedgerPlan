export interface User {
  userId: string
  nickname: string
  email: string
  permissions: string[]
}

export interface Session extends User {
  token: string
}

export interface TaskDetails {
  title: string
  plannedDate: string
  startTime: string | null
  location: string | null
  estimatedCost: number | null
  currency: string | null
}

export interface Task extends TaskDetails {
  id: number
  completed: boolean
}

export interface TaskExpense {
  taskId: number
  actualCost: number
  currency: string
  transactionCount: number
}

export interface DailyPlan {
  date: string
  tasks: Task[]
  expenses: TaskExpense[]
  estimatedTotals: Record<string, number>
}

export interface Ledger {
  id: number
  ledgerName: string
  currency: string
  totalInAmount: number
  totalOutAmount: number
}

export interface Account {
  id: number
  accountName: string
  type: number
  balance: number
  archived: boolean
}

export interface Category {
  id: number
  parentId: number | null
  categoryName: string
  type: number
}

export interface TransactionDetails {
  planTaskId?: number | null
  type: number
  amount: number
  categoryId: number | null
  sourceAccountId: number | null
  destinationAccountId: number | null
  transactionTime: string
  remark: string
}

export interface Transaction extends Omit<TransactionDetails, 'remark'> {
  id: number
  remark: string | null
}

export interface TransactionFilter {
  planTaskId?: number
  accountId?: number
  categoryId?: number
  startTime?: string
  endTime?: string
  type?: number
  keyword?: string
  lastTransactionTime?: string
  lastTransactionId?: number
}

export interface TransactionPage {
  items: Transaction[]
  hasMore: boolean
}

export interface CategoryBudget {
  categoryId: number
  categoryName: string
  limitAmount: number
  spentAmount: number
  remainingAmount: number
  exceeded: boolean
}

export interface LedgerApi {
  getDay(date: string, signal?: AbortSignal): Promise<DailyPlan>
  saveTask(details: TaskDetails, id: number | undefined, requestId: string): Promise<Task>
  completeTask(id: number, completed: boolean): Promise<void>
  deleteTask(id: number): Promise<void>
  getLedger(signal?: AbortSignal): Promise<Ledger>
  getAccounts(ledgerId: number, signal?: AbortSignal): Promise<Account[]>
  addAccount(ledgerId: number, accountName: string, type: number, requestId: string): Promise<void>
  updateAccount(ledgerId: number, id: number, accountName: string, archived: boolean): Promise<void>
  getCategories(ledgerId: number, signal?: AbortSignal): Promise<Category[]>
  getTransactions(ledgerId: number, filter: TransactionFilter, signal?: AbortSignal): Promise<TransactionPage>
  saveTransaction(ledgerId: number, details: TransactionDetails, id: number | undefined, requestId: string): Promise<void>
  deleteTransaction(id: number): Promise<void>
  getBudgets(ledgerId: number, month: string, signal?: AbortSignal): Promise<CategoryBudget[]>
  saveBudget(ledgerId: number, month: string, categoryId: number, limitAmount: number): Promise<void>
  deleteBudget(ledgerId: number, month: string, categoryId: number): Promise<void>
}

export const TRANSACTION_PAGE_SIZE = 20

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message)
  }
}

const apiBase = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')

async function request<T>(path: string, options: RequestInit = {}, token?: string): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json')
  if (options.body) headers.set('Content-Type', 'application/json')
  if (token) headers.set('satoken', token)
  const timeout = AbortSignal.timeout(12000)
  const signal = options.signal ? AbortSignal.any([options.signal, timeout]) : timeout
  let response: Response
  let result: { success: boolean; data: T; message?: string }
  try {
    response = await fetch(apiBase + path, { ...options, headers, signal })
    result = await response.json()
  } catch (error) {
    if (options.signal?.aborted) throw error
    if (timeout.aborted) throw new ApiError(408, '请求超时，请检查网络后重试。')
    throw new ApiError(0, '未收到有效响应，请检查连接后重试。')
  }
  if (response.ok && typeof result?.success !== 'boolean') throw new ApiError(0, '响应格式错误，请核对操作结果。')
  if (!response.ok || !result?.success) {
    const fallback = response.status === 401 ? '登录已过期，请重新登录。' : '服务暂不可用，请稍后重试。'
    throw new ApiError(response.status, result?.message || fallback)
  }
  return result.data
}

function body(method: string, data?: unknown, headers?: HeadersInit): RequestInit {
  return { method, body: data === undefined ? undefined : JSON.stringify(data), headers }
}

export const authApi = {
  sendCode: (email: string) => request<void>('/auth/send-code', body('POST', { email })),
  login: (email: string, code: string) => request<Session>('/auth/login', body('POST', { email, code, rememberMe: false })),
  logout: (token: string) => request<void>('/auth/logout', body('POST'), token),
}

interface TransactionRow extends Omit<Transaction, 'type' | 'categoryId'> {
  transactionType: { key: number }
  categoryPair: { key: number | null } | null
}

export function createGatewayApi(token: string, onExpired: () => void): LedgerApi {
  const call = async <T>(path: string, options?: RequestInit) => {
    try {
      return await request<T>(path, options, token)
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) onExpired()
      throw error
    }
  }

  return {
    getDay: (date, signal) => call(`/plan/tasks?date=${date}`, { signal }),
    saveTask: (details, id, requestId) => id === undefined
      ? call('/plan/tasks', body('POST', details, { 'Idempotency-Key': requestId }))
      : call(`/plan/tasks/${id}`, body('PUT', details)),
    completeTask: (id, completed) => call(`/plan/tasks/${id}/completion`, body('PATCH', { completed })),
    deleteTask: (id) => call(`/plan/tasks/${id}`, body('DELETE')),
    getLedger: (signal) => call('/ledger', { signal }),
    getAccounts: (ledgerId, signal) => call(`/account/${ledgerId}`, { signal }),
    addAccount: (ledgerId, accountName, type, requestId) =>
      call(`/account/${ledgerId}`, body('POST', { accountName, type }, { 'Idempotency-Key': requestId })),
    updateAccount: (ledgerId, id, accountName, archived) => call(`/account/${ledgerId}/${id}`, body('PUT', { accountName, archived })),
    getCategories: (ledgerId, signal) => call('/category/query/list', { ...body('POST', { ledgerId }), signal }),
    async getTransactions(ledgerId, filter, signal) {
      const [page] = await call<{ items: TransactionRow[]; hasMore: boolean }[]>('/transaction/listTransactionByLeger',
        { ...body('POST', { transactions: [{ ledgerId, ...filter, size: TRANSACTION_PAGE_SIZE }] }), signal })
      return {
        hasMore: page.hasMore,
        items: page.items.map(({ transactionType, categoryPair, ...row }) => ({
          ...row, type: transactionType.key, categoryId: categoryPair?.key ?? null,
        })),
      }
    },
    async saveTransaction(ledgerId, details, id, requestId) {
      const transaction = { ledgerId, ...details, transactionId: id }
      if (id !== undefined) {
        await call('/transaction/updateTransaction', body('POST', { transaction }))
        return
      }
      const receipt = await call<{ transactionId: number }>('/transaction/createTransaction',
        body('POST', { transaction }, { 'Idempotency-Key': requestId }))
      if (!receipt?.transactionId) throw new ApiError(0, '未收到流水编号，请核对操作结果。')
    },
    deleteTransaction: (id) => call(`/transaction/deleteTransaction/${id}`, body('POST')),
    async getBudgets(ledgerId, month, signal) {
      return (await call<{ items: CategoryBudget[] }>(`/budget/${ledgerId}/${month}`, { signal })).items
    },
    saveBudget: (ledgerId, month, categoryId, limitAmount) => call(`/budget/${ledgerId}/${month}/${categoryId}`, body('PUT', { limitAmount })),
    deleteBudget: (ledgerId, month, categoryId) => call(`/budget/${ledgerId}/${month}/${categoryId}`, body('DELETE')),
  }
}
