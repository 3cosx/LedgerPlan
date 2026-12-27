import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { chromium } from 'playwright-core'
import { createServer } from 'vite'

let browser, server, origin

before(async () => {
  server = await createServer({ server: { host: '127.0.0.1', port: 0, hmr: false, watch: null }, logLevel: 'error' })
  await server.listen()
  origin = server.resolvedUrls.local[0]
  browser = await chromium.launch(process.env.BROWSER_PATH
    ? { executablePath: process.env.BROWSER_PATH }
    : { channel: process.platform === 'win32' ? 'msedge' : 'chrome' })
})

after(async () => {
  await browser?.close()
  await server?.close()
})

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
const button = (page, name) => page.getByRole('button', { name, exact: true })
const task = { id: 1, title: '取快递', startTime: '09:30', completed: false, location: '东门', currency: 'CNY', estimatedCost: 12 }
const result = (route, data) => route.fulfill({ json: { success: true, data } })
const fail = (route, message) => route.fulfill({ status: 500, json: { success: false, message } })

async function open(t, routeHandler, options = {}, permissions = ['plan:manage', 'bookkeeping:manage']) {
  const page = await browser.newPage({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', ...options })
  const errors = []
  page.setDefaultTimeout(7000)
  page.on('pageerror', (error) => errors.push(error.message))
  t.after(async () => {
    await page.close()
    assert.deepEqual(errors, [])
  })
  if (routeHandler) {
    await page.addInitScript((permissions) => {
      sessionStorage.setItem('ledgerplan-session', JSON.stringify({ token: 'test', userId: '42', nickname: '本地测试',
        permissions }))
      const start = new Map()
      window.timings = []
      new MutationObserver(() => {
        for (const selector of ['.skeleton--agenda', '.skeleton--agenda[data-visible="true"]', '.button-spinner']) {
          if (document.querySelector(selector)) {
            if (!start.has(selector)) start.set(selector, performance.now())
          } else if (start.has(selector)) {
            window.timings.push({ selector, from: start.get(selector), to: performance.now() })
            start.delete(selector)
          }
        }
      }).observe(document, { subtree: true, attributes: true, childList: true })
    }, permissions)
    await page.route('**/api/**', async (route) => {
      const request = route.request()
      const url = new URL(request.url())
      const path = url.pathname.slice(4)
      if (await routeHandler(route, path, request, url)) return
      if (path === '/plan/tasks') {
        const date = url.searchParams.get('date')
        return result(route, { date, tasks: [{ ...task, plannedDate: date }], expenses: [], estimatedTotals: { CNY: 12 } })
      }
      if (path === '/ledger') return result(route, { id: 10, ledgerName: '我的账本', currency: 'CNY', totalInAmount: 30, totalOutAmount: 0 })
      if (path === '/account/10') return result(route, [{ id: 3, accountName: '现金', archived: false, balance: 30, type: 1 }])
      if (path === '/category/query/list') return result(route, [{ id: 8, categoryName: '日用', type: 2 }])
      errors.push(path)
      await fail(route, '测试中出现未声明的接口')
    })
  }
  await page.goto(origin)
  return page
}

test('300 ms 内不闪现独立加载态，慢查询和按钮反馈至少保留 500 ms', async (t) => {
  let saves = 0
  const page = await open(t, async (route, path, request, url) => {
    if (path !== '/plan/tasks') return
    if (request.method() === 'POST') {
      saves++
      await sleep(420)
      await result(route, { id: 5, ...request.postDataJSON(), completed: false })
    } else {
      const date = url.searchParams.get('date')
      await sleep(430)
      await result(route, { date, tasks: [{ ...task, plannedDate: date }], expenses: [], estimatedTotals: { CNY: 12 } })
    }
    return true
  })
  await button(page, '完成任务：取快递').waitFor()
  const times = await page.evaluate(() => window.timings)
  const shown = times.find((item) => item.selector.includes('data-visible'))
  const panel = times.find((item) => item.selector === '.skeleton--agenda')
  assert.ok(shown.from - panel.from >= 285, JSON.stringify(times))
  assert.ok(shown.to - shown.from >= 485, JSON.stringify(times))
  await button(page, '快速添加').click()
  const quick = page.getByRole('textbox', { name: '快速添加任务' })
  await quick.fill('买菜')
  const add = button(page, '添加')
  const width = await add.evaluate((el) => el.offsetWidth)
  await quick.press('Enter')
  await quick.press('Enter')
  await add.locator('.button-spinner').waitFor()
  assert.equal(await add.isDisabled(), true)
  assert.equal(await add.evaluate((el) => el.offsetWidth), width)
  assert.equal(await add.locator('.button-label').evaluate((el) => getComputedStyle(el).opacity), '1')
  await add.locator('.button-spinner').waitFor({ state: 'detached' })
  const spinner = await page.evaluate(() => window.timings.find((item) => item.selector === '.button-spinner'))
  assert.ok(spinner.to - spinner.from >= 485, JSON.stringify(spinner))
  assert.equal(saves, 1)
})

test('快速查询没有骨架，勾选失败回滚当前项，重试不影响另一项', async (t) => {
  let attempts = 0
  const page = await open(t, async (route, path, request, url) => {
    if (path === '/plan/tasks') {
      const date = url.searchParams.get('date')
      const tasks = [{ ...task, plannedDate: date }, { ...task, id: 2, title: '买菜', plannedDate: date }]
      await result(route, { date, tasks, expenses: [], estimatedTotals: { CNY: 24 } })
    } else if (path.endsWith('/completion')) {
      if (path.includes('/1/') && ++attempts === 1) {
        await sleep(380)
        await fail(route, '暂时无法保存')
      } else await result(route, null)
    } else return
    return true
  })
  await button(page, '完成任务：取快递').click()
  await button(page, '恢复待办：取快递').waitFor()
  await button(page, '完成任务：买菜').click()
  await page.getByRole('alert').waitFor()
  await button(page, '完成任务：取快递').waitFor()
  await button(page, '恢复待办：买菜').waitFor()
  await button(page, '重试').click()
  await button(page, '恢复待办：取快递').waitFor()
  assert.equal(await page.locator('.task-check[aria-pressed="true"]').count(), 2)
  assert.equal(await page.evaluate(() => window.timings.some((item) => item.selector.includes('data-visible'))), false)
})

test('流水响应丢失后刷新沿用原请求，新建相同流水使用不同请求号', async (t) => {
  const writes = []
  const page = await open(t, async (route, path, request) => {
    if (path !== '/transaction/createTransaction') return
    writes.push({ key: request.headers()['idempotency-key'], body: request.postDataJSON() })
    if (writes.length === 1) await route.abort('connectionreset')
    else await result(route, { transactionId: writes.length - 1 })
    return true
  })
  async function pay() {
    await button(page, '记一笔：取快递').click()
    const dialog = page.getByRole('dialog')
    assert.equal(await dialog.getByLabel(/^金额/).inputValue(), '12')
    await dialog.getByLabel('付款账户').selectOption('3')
    await dialog.getByLabel('分类').selectOption('8')
    await dialog.getByLabel('交易时间').fill('2026-01-01T14:00')
    await button(page, '确认记账').click()
  }
  await pay()
  await button(page, '用原请求重试').waitFor()
  await page.reload()
  await button(page, '记一笔').click()
  await button(page, '用原请求重试').click()
  await page.getByRole('dialog').waitFor({ state: 'hidden' })
  await pay()
  await page.getByRole('dialog').waitFor({ state: 'hidden' })
  assert.equal(writes.length, 3)
  assert.match(writes[0].key, /^[0-9a-f]{32}$/)
  assert.equal(writes[0].body.transaction.planTaskId, 1)
  assert.deepEqual(writes[0], writes[1])
  assert.deepEqual(writes[0].body, writes[2].body)
  assert.notEqual(writes[0].key, writes[2].key)
  assert.equal(await page.evaluate(() => sessionStorage.getItem('ledgerplan-pending:42:10')), null)
})

test('手机端可用空白时间创建任务，日期切换和编辑表单没有横向溢出', async (t) => {
  const page = await open(t, null, { viewport: { width: 320, height: 720 }, isMobile: true,
    hasTouch: true, reducedMotion: 'reduce' })
  await button(page, '明天').click()
  await button(page, '按小时查看').click()
  await page.locator('.hour-empty').first().click()
  const dialog = page.getByRole('dialog')
  const time = await dialog.getByLabel('开始时间').inputValue()
  assert.match(time, /^\d\d:00$/)
  await dialog.getByLabel('任务名称').fill('周末出游')
  await dialog.getByLabel('地点').fill('市图书馆')
  await dialog.getByLabel('预计花费').fill('12.50')
  assert.equal(await dialog.evaluate((el) => el.scrollWidth <= el.clientWidth), true)
  assert.equal(await dialog.locator('input').evaluateAll((inputs) => inputs.every(
    (input) => parseFloat(getComputedStyle(input).fontSize) >= 16)), true)
  await button(page, '保存任务').click()
  await button(page, '编辑：周末出游').waitFor()
  await button(page, '列表视图').click()
  for (const width of [320, 390, 768, 1024, 1440]) {
    await page.setViewportSize({ width, height: 844 })
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true)
  }
})

test('工作台的菜单、待办和键盘搜索能进入相应表单与筛选结果', async (t) => {
  const page = await open(t, null, { viewport: { width: 1000, height: 878 } })
  await button(page, '编辑：去咖啡店写方案').waitFor()
  const dialog = page.getByRole('dialog')
  await button(page, '更多新建操作').click()
  await page.getByRole('menuitem', { name: '新建账户' }).click()
  await dialog.getByLabel('账户名称').waitFor()
  await page.keyboard.press('Escape')
  await dialog.waitFor({ state: 'hidden' })
  await button(page, '查看今日待办').click()
  await dialog.getByRole('button', { name: /去咖啡店写方案/ }).click()
  assert.equal(await dialog.getByLabel('地点').inputValue(), '东街咖啡')
  await button(page, '取消').click()
  await dialog.waitFor({ state: 'hidden' })

  for (const text of ['早餐', '地铁']) {
    await page.keyboard.press('Control+k')
    const search = dialog.getByRole('searchbox')
    await search.waitFor()
    assert.equal(await search.evaluate((el) => el === document.activeElement), true)
    await search.fill(text)
    await button(page, '搜索流水中的“' + text + '”').click()
    await dialog.waitFor({ state: 'hidden' })
    await page.getByRole('cell').getByText(text, { exact: true }).waitFor()
    assert.equal(await page.getByLabel('搜索流水备注').inputValue(), text)
    assert.equal(await page.locator('tbody tr').count(), 1)
  }
  await page.getByRole('link', { name: /支付宝/ }).click()
  await button(page, '编辑流水 转入日常消费账户').waitFor()
  assert.equal(await page.getByLabel('筛选账户').inputValue(), '2')
  assert.equal(await page.getByLabel('搜索流水备注').inputValue(), '')
})

test('只有日程权限时不加载资金数据，日程筛选、日历和直接访问都尊重权限', async (t) => {
  const paths = []
  const page = await open(t, async (_, path) => { paths.push(path) }, {}, ['plan:manage'])
  await button(page, '编辑：取快递').waitFor()
  assert.equal(await button(page, '记一笔：取快递').count(), 0)
  assert.equal(await page.getByRole('link', { name: '月度预算' }).count(), 0)
  await button(page, '筛选任务，全部任务').click()
  await page.getByRole('menuitem', { name: '已完成' }).click()
  await page.getByText('没有符合条件的任务').waitFor()
  await button(page, '明天').click()
  await button(page, '编辑：取快递').waitFor()
  await button(page, '今天').click()
  await page.goto(new URL('/transactions', origin).href)
  await button(page, '编辑：取快递').waitFor()
  assert.deepEqual([...new Set(paths)], ['/plan/tasks'])
})

test('缺少流水编号时保留原请求，账户归档后仍可核对或重试', async (t) => {
  const keys = []
  const page = await open(t, async (route, path, request) => {
    if (path === '/account/10' && keys.length) {
      await result(route, [{ id: 3, accountName: '现金', archived: true, balance: 18, type: 1 }])
      return true
    }
    if (path !== '/transaction/createTransaction') return
    keys.push(request.headers()['idempotency-key'])
    await result(route, keys.length === 1 ? {} : { transactionId: 7 })
    return true
  })
  await button(page, '记一笔：取快递').click()
  const dialog = page.getByRole('dialog')
  await dialog.getByLabel('付款账户').selectOption('3')
  await dialog.getByLabel('分类').selectOption('8')
  await button(page, '确认记账').click()
  await dialog.getByText('有一笔流水待确认').waitFor()
  assert.equal(await page.locator('.notice').count(), 0)
  await page.reload()
  await button(page, '记一笔').click()
  await button(page, '用原请求重试').click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(keys.length, 2)
  assert.equal(keys[1], keys[0])
  assert.equal(await page.evaluate(() => sessionStorage.getItem('ledgerplan-pending:42:10')), null)
})

test('连续切换日期时保留周历，旧查询晚到也不会覆盖新任务与费用', async (t) => {
  let firstDay, slowDay
  const gate = Promise.withResolvers()
  const finished = Promise.withResolvers()
  t.after(() => gate.resolve())
  const page = await open(t, async (route, path, _, url) => {
    if (path !== '/plan/tasks') return
    const date = url.searchParams.get('date')
    if (!firstDay) firstDay = date
    if (date !== firstDay && !slowDay) slowDay = date
    if (date === slowDay) await gate.promise
    await result(route, { date, tasks: [{ ...task, title: date, plannedDate: date }],
      expenses: [], estimatedTotals: { CNY: 12 } })
    if (date === slowDay) finished.resolve()
    return true
  })
  await page.locator('.task-content').waitFor()
  await button(page, '明天').click()
  await page.locator('.skeleton--agenda[data-visible="true"]').waitFor()
  assert.equal(await page.getByRole('status').count(), 1)
  await button(page, '后一天').click()
  await page.locator('.task-content').waitFor()
  const latest = new URL(page.url()).searchParams.get('date')
  assert.notEqual(latest, slowDay)
  gate.resolve()
  await finished.promise
  await page.evaluate(() => new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve))))
  assert.equal(await page.locator('.task-content').textContent(), latest)
  assert.equal(await page.locator('.cost-item strong').textContent(), latest)
  assert.equal(await page.locator('.event span').textContent(), latest)
})

test('桌面工作台保持参考布局，手机端主要控件达到 44 像素', async (t) => {
  const page = await open(t, null, { viewport: { width: 1000, height: 878 }, reducedMotion: 'reduce' })
  await button(page, '编辑：去咖啡店写方案').waitFor()
  const sizes = await page.evaluate(() => ['.sidebar', '.topbar', '.agenda', '.task-row', '.schedule', '.daily-cost']
    .map((selector) => {
      const el = document.querySelector(selector)
      const { x, y, width, height } = el.getBoundingClientRect()
      return [x, y, width, height].map(Math.round)
    }))
  assert.deepEqual(sizes, [[0, 0, 220, 878], [220, 0, 780, 64], [244, 220, 732, 284],
    [244, 312, 732, 48], [244, 516, 360, 346], [616, 516, 360, 346]])
  for (const width of [320, 390, 768]) {
    await page.setViewportSize({ width, height: 844 })
    const small = await page.locator('button:visible, a:visible').evaluateAll((elements) =>
      elements.filter((el) => el.offsetWidth < 44 || el.offsetHeight < 44).map((el) => el.ariaLabel || el.textContent))
    assert.deepEqual(small, [])
  }
})
