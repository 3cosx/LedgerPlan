export function dateKey(date: Date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function parseDay(key: string) {
  const [year, month, day] = key.split('-').map(Number)
  return new Date(year, month - 1, day, 12)
}

export function offsetDay(key: string, days: number) {
  const date = parseDay(key)
  date.setDate(date.getDate() + days)
  return dateKey(date)
}

export function dayLabel(key: string, includeYear = false) {
  return new Intl.DateTimeFormat('zh-CN', {
    year: includeYear ? 'numeric' : undefined, month: 'long', day: 'numeric', weekday: 'long',
  }).format(parseDay(key))
}

export function money(value: number, currency: string) {
  try {
    return new Intl.NumberFormat('zh-CN', {
      style: 'currency', currency, currencyDisplay: 'narrowSymbol', minimumFractionDigits: 2, maximumFractionDigits: 2,
    }).format(value)
  } catch {
    return `${currency} ${value.toFixed(2)}`
  }
}

export function timeInputValue(date = new Date()) {
  return `${dateKey(date)}T${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

export function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : '操作失败，请重试。'
}
