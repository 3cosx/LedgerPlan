# LedgerPlan Web

React、TypeScript 和 Vite 前端。日程是默认首页，资金账户、交易流水和月度预算各有独立页面。

工作台参照 [Vibe Design 017 的 Kite 演示](https://vibedesign.tips/zh/017-loading-states/)。桌面采用白色侧栏、浅灰画布、黑色新建按钮和任务表格，底部并列周历与任务费用。手机使用底部导航，时间和地点显示在任务名称下面。按小时安排任务的视图保留在时钟按钮中，参考 [Personal OS](https://github.com/Mapl6/personal-os)。

- 点击日期打开月历。周历可以连续切换日期，待办与已完成任务通过表头筛选。
- `Ctrl K` 或 `⌘ K` 打开搜索，查找所选日期的任务和地点，也可以搜索流水备注。铃铛显示今天的待办。
- 新建任务可以填写时间、地点、预计花费和币种。实际支出单独确认，点击已记金额查看关联流水。账户快捷入口直达筛选后的流水。
- 后端使用 `plan:manage` 管理日程，用 `bookkeeping:manage` 记账。工作台的月度预算会用到账本、分类和预算接口，因此同时需要两项权限。

## 等待与防重复提交

列表和按钮均在请求持续 300 毫秒后显示加载反馈，显示后至少保留 500 毫秒。查询支持取消和 12 秒超时。任务勾选可以立即显示并在失败时回滚。流水、账户、预算和删除操作等待服务端确认。

新建流水使用 [Idempotency-Key](../docs/accounting-refactor.md#创建防重)。登录后按用户和账本在当前标签页的 `sessionStorage` 暂存一笔待确认请求，含请求号和提交内容。遇到断网、超时或响应缺少流水编号，刷新后重新点“记一笔”，可以核对流水或用原请求重试。成功或手动确认关闭后清除待确认记录。关闭标签页后无法依靠此缓存恢复。独立新建的交易使用新请求号。

## 本地运行

开发和测试建议使用 Node.js 22.12 或更新的 LTS 版本。从仓库根目录执行以下命令。

```sh
cd ledger-plan-web
npm ci
npm run dev
```

打开 [本地前端](http://localhost:5173/)。未登录时，演示数据保存在当前浏览器。邮箱验证码登录后，页面读取和修改 Java 服务中的个人数据。

Vite 将 `/api` 下的请求去掉路径前缀，再转发到 `http://127.0.0.1:4080`。在 `ledger-plan-web/.env.local` 中设置 `LEDGERPLAN_GATEWAY_URL` 可切换开发网关。网关和用户服务的配置见 [user 与 gateway 模块说明](../docs/user-gateway.md)，日程的表和接口见 [个人任务规划](../docs/task-planning.md)。

## 浏览器回归与构建

回归测试使用 Playwright Core 启动独立 Vite 服务。Windows 默认使用 Edge，其他平台默认使用 Chrome。可通过 `BROWSER_PATH` 指定 Chromium 系浏览器可执行文件。测试使用隔离浏览器上下文、演示数据和模拟接口，不向真实网关记账。

```sh
npm test
npm run build
```

部署 `dist/`。静态服务器将 `/api` 请求去掉前缀后转发到网关，并将其他非文件路由回退到 `index.html`。如果浏览器直接请求独立网关域名，在构建时将 `VITE_API_BASE_URL` 设置为网关地址。

如果 Windows 构建日志显示 esbuild 无法清理用户临时目录，可在 `ledger-plan-web` 下从当前 PowerShell 会话指定临时目录。

```powershell
$ledgerPlanBuildTemp = New-Item -ItemType Directory -Force -Path './node_modules/.cache/ledgerplan-tmp'
$env:TEMP = $ledgerPlanBuildTemp.FullName
$env:TMP = $ledgerPlanBuildTemp.FullName
npm run build
```
