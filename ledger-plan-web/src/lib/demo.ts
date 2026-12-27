import { TRANSACTION_PAGE_SIZE, type Account, type Category, type LedgerApi, type Task, type Transaction } from './api'
import { dateKey, offsetDay } from './format'

interface DemoData {
  nextId: number
  tasks: Task[]
  accounts: Account[]
  transactions: Transaction[]
  budgets: { month: string; categoryId: number; amount: number }[]
}

const storageKey = 'ledgerplan-demo-v1'
const categories: Category[] = [
  { id: 1, parentId: null, categoryName: '工资', type: 1 },
  { id: 2, parentId: null, categoryName: '其他收入', type: 1 },
  { id: 3, parentId: null, categoryName: '餐饮', type: 2 },
  { id: 4, parentId: null, categoryName: '交通', type: 2 },
  { id: 5, parentId: null, categoryName: '购物', type: 2 },
  { id: 6, parentId: null, categoryName: '居住', type: 2 },
  { id: 7, parentId: null, categoryName: '休闲', type: 2 },
]

function seed(): DemoData {
  const today = dateKey(new Date())
  const tomorrow = offsetDay(today, 1)
  const month = today.slice(0, 7)
  return {
    nextId: 100,
    accounts: [
      { id: 1, accountName: '招商银行卡', type: 2, balance: 0, archived: false },
      { id: 2, accountName: '支付宝', type: 4, balance: 0, archived: false },
      { id: 3, accountName: '现金', type: 1, balance: 0, archived: false },
    ],
    tasks: [
      { id: 1, title: '和同事吃早餐', plannedDate: today, startTime: '08:45', location: '面包店', estimatedCost: 30, currency: 'CNY', completed: true },
      { id: 2, title: '预订周末羽毛球场', plannedDate: today, startTime: null, location: '体育中心', estimatedCost: 80, currency: 'CNY', completed: false },
      { id: 3, title: '去咖啡店写方案', plannedDate: today, startTime: '14:00', location: '东街咖啡', estimatedCost: 42, currency: 'CNY', completed: false },
      { id: 4, title: '购买本周食材', plannedDate: today, startTime: '18:30', location: '社区超市', estimatedCost: 120, currency: 'CNY', completed: false },
      { id: 5, title: '看一章书', plannedDate: tomorrow, startTime: null, location: null, estimatedCost: null, currency: null, completed: false },
      { id: 6, title: '晨跑', plannedDate: tomorrow, startTime: '07:30', location: '滨河公园', estimatedCost: null, currency: null, completed: false },
      { id: 7, title: '和朋友吃午饭', plannedDate: tomorrow, startTime: '12:00', location: '市中心', estimatedCost: 85, currency: 'CNY', completed: false },
    ],
    transactions: [
      { id: 10, type: 1, amount: 16800, categoryId: 1, sourceAccountId: null, destinationAccountId: 1, transactionTime: `${month}-01T09:00:00`, remark: '本月工资' },
      { id: 11, type: 3, amount: 2000, categoryId: null, sourceAccountId: 1, destinationAccountId: 2, transactionTime: `${month}-01T09:20:00`, remark: '转入日常消费账户' },
      { id: 12, type: 3, amount: 500, categoryId: null, sourceAccountId: 1, destinationAccountId: 3, transactionTime: `${month}-01T10:00:00`, remark: '提取现金' },
      { id: 13, type: 2, amount: 3200, categoryId: 6, sourceAccountId: 1, destinationAccountId: null, transactionTime: `${month}-01T10:30:00`, remark: '本月房租' },
      { id: 14, type: 2, planTaskId: 1, amount: 28, categoryId: 3, sourceAccountId: 2, destinationAccountId: null, transactionTime: `${today}T08:45:00`, remark: '早餐' },
      { id: 15, type: 2, amount: 6, categoryId: 4, sourceAccountId: 2, destinationAccountId: null, transactionTime: `${today}T09:15:00`, remark: '地铁' },
      { id: 16, type: 2, amount: 186, categoryId: 5, sourceAccountId: 1, destinationAccountId: null, transactionTime: `${today}T11:25:00`, remark: '生活用品' },
    ],
    budgets: [
      { month, categoryId: 3, amount: 900 }, { month, categoryId: 4, amount: 280 },
      { month, categoryId: 5, amount: 550 }, { month, categoryId: 6, amount: 3500 },
    ],
  }
}

function read(): DemoData {
  const saved = localStorage.getItem(storageKey)
  if (saved) return JSON.parse(saved) as DemoData
  const initial = seed()
  localStorage.setItem(storageKey, JSON.stringify(initial))
  return initial
}

function mutate<T>(change: (data: DemoData) => T) {
  const data = read()
  const result = change(data)
  localStorage.setItem(storageKey, JSON.stringify(data))
  return result
}

function required<T extends { id: number }>(rows: T[], id: number) {
  const row = rows.find((item) => item.id === id)
  if (!row) throw new Error('记录已不存在，请刷新后重试。')
  return row
}

function inCents(value: number) {
  return Math.round(value * 100)
}

export const demoApi: LedgerApi = {
  async getDay(date) {
    const data = read()
    const tasks = data.tasks.filter((task) => task.plannedDate === date)
      .sort((a, b) => (a.startTime || '99:00').localeCompare(b.startTime || '99:00') || a.id - b.id)
    const cents: Record<string, number> = {}
    for (const task of tasks) {
      if (task.estimatedCost !== null && task.currency) {
        cents[task.currency] = (cents[task.currency] || 0) + inCents(task.estimatedCost)
      }
    }
    const expenses = tasks.flatMap((task) => {
      const rows = data.transactions.filter((row) => row.planTaskId === task.id && row.type === 2)
      if (!rows.length) return []
      const actualCost = rows.reduce((sum, row) => sum + inCents(row.amount), 0) / 100
      return [{ taskId: task.id, actualCost, currency: 'CNY', transactionCount: rows.length }]
    })
    return { date, tasks, expenses, estimatedTotals: Object.fromEntries(Object.entries(cents).map(([key, value]) => [key, value / 100])) }
  },
  async saveTask(details, id) {
    return mutate((data) => {
      if (id !== undefined) return Object.assign(required(data.tasks, id), details)
      const task = { ...details, id: data.nextId++, completed: false }
      data.tasks.push(task)
      return task
    })
  },
  async completeTask(id, completed) {
    mutate((data) => { required(data.tasks, id).completed = completed })
  },
  async deleteTask(id) {
    mutate((data) => { data.tasks = data.tasks.filter((task) => task.id !== id) })
  },
  async getLedger() {
    const data = read()
    const total = (type: number) => data.transactions.filter((row) => row.type === type)
      .reduce((amount, row) => amount + inCents(row.amount), 0) / 100
    return { id: 1, ledgerName: '我的账本', currency: 'CNY', totalInAmount: total(1), totalOutAmount: total(2) }
  },
  async getAccounts() {
    const data = read()
    return data.accounts.map((account) => ({
      ...account,
      balance: data.transactions.reduce((balance, row) => {
        if (row.sourceAccountId === account.id) return balance - inCents(row.amount)
        if (row.destinationAccountId === account.id) return balance + inCents(row.amount)
        return balance
      }, 0) / 100,
    })).sort((a, b) => Number(a.archived) - Number(b.archived) || a.id - b.id)
  },
  async addAccount(_ledgerId, accountName, type) {
    mutate((data) => {
      if (data.accounts.some((account) => account.accountName === accountName)) throw new Error('已有同名账户。')
      data.accounts.push({ id: data.nextId++, accountName, type, balance: 0, archived: false })
    })
  },
  async updateAccount(_ledgerId, id, accountName, archived) {
    mutate((data) => {
      if (data.accounts.some((account) => account.id !== id && account.accountName === accountName)) throw new Error('已有同名账户。')
      Object.assign(required(data.accounts, id), { accountName, archived })
    })
  },
  async getCategories() { return categories },
  async getTransactions(_ledgerId, filter) {
    const result = read().transactions.filter((row) => {
      if (filter.planTaskId && row.planTaskId !== filter.planTaskId) return false
      if (filter.accountId && row.sourceAccountId !== filter.accountId && row.destinationAccountId !== filter.accountId) return false
      if (filter.categoryId && row.categoryId !== filter.categoryId) return false
      if (filter.startTime && row.transactionTime < filter.startTime) return false
      if (filter.endTime && row.transactionTime > filter.endTime) return false
      if (filter.type && row.type !== filter.type) return false
      if (filter.keyword && !row.remark?.toLowerCase().includes(filter.keyword.toLowerCase())) return false
      if (filter.lastTransactionTime && filter.lastTransactionId !== undefined) {
        return row.transactionTime < filter.lastTransactionTime
          || (row.transactionTime === filter.lastTransactionTime && row.id < filter.lastTransactionId)
      }
      return true
    }).sort((a, b) => b.transactionTime.localeCompare(a.transactionTime) || b.id - a.id)
    return { items: result.slice(0, TRANSACTION_PAGE_SIZE), hasMore: result.length > TRANSACTION_PAGE_SIZE }
  },
  async saveTransaction(_ledgerId, details, id) {
    mutate((data) => {
      const transactionTime = details.transactionTime.length === 16 ? `${details.transactionTime}:00` : details.transactionTime
      const normalized = { ...details, transactionTime }
      const row = id === undefined ? null : required(data.transactions, id)
      const planTaskId = row ? row.planTaskId : details.planTaskId
      if (planTaskId != null) {
        if (details.type !== 2) throw new Error('只有支出可以关联任务。')
        if (!row) required(data.tasks, planTaskId)
      }
      if (row) Object.assign(row, normalized, { planTaskId })
      else data.transactions.push({ ...normalized, id: data.nextId++ })
    })
  },
  async deleteTransaction(id) {
    mutate((data) => { data.transactions = data.transactions.filter((row) => row.id !== id) })
  },
  async getBudgets(_ledgerId, month) {
    const data = read()
    return data.budgets.filter((budget) => budget.month === month).map((budget) => {
      const spent = data.transactions.filter((row) => row.type === 2 && row.categoryId === budget.categoryId
        && row.transactionTime.startsWith(month)).reduce((sum, row) => sum + inCents(row.amount), 0)
      const remaining = inCents(budget.amount) - spent
      return { categoryId: budget.categoryId, categoryName: required(categories, budget.categoryId).categoryName,
        limitAmount: budget.amount, spentAmount: spent / 100, remainingAmount: remaining / 100, exceeded: remaining < 0 }
    })
  },
  async saveBudget(_ledgerId, month, categoryId, amount) {
    mutate((data) => {
      const budget = data.budgets.find((row) => row.month === month && row.categoryId === categoryId)
      if (budget) budget.amount = amount
      else data.budgets.push({ month, categoryId, amount })
    })
  },
  async deleteBudget(_ledgerId, month, categoryId) {
    mutate((data) => { data.budgets = data.budgets.filter((row) => row.month !== month || row.categoryId !== categoryId) })
  },
}
