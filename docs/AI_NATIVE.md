# AI-native 开发闭环

本文定义在本仓库中由 AI 主导、人工把关的开发闭环：每一步的输入、动作、产物与出口条件。
原则：**可执行、可复核、不编造**。任何数字必须来自实际命令输出，无法确认写“待确认”。

## 1. 闭环总览

```
读规范 → 设计 → 编码 → 构建 → API/UI 验证 → 修复 → 提交
  ↑                                                   │
  └──────────────── 文档回写（spec/ADR/tasks/verification）┘
```

闭环以“证据”为单位推进：每一步都要留下可复现的命令与结果，而不是结论性描述。

## 2. 七步流程

| 步骤 | 动作 | 产物 | 出口条件 |
|---|---|---|---|
| 1 读规范 | 读 `AGENTS.md` → `docs/spec/P0.md` → 相关 ADR → `docs/tasks/P0.md` → `docs/verification.md`；再读被测源码（控制器/服务/表结构） | 事实清单（模块、端口、表、接口、权限点） | 能说出改动点所在模块与现有约束；与当前代码矛盾处以代码为准并记录 |
| 2 设计 | 明确行为变化与边界；列出受影响接口/页面/表；判断是否触发 ADR（不可逆选择） | 变更说明（可选草稿 `docs/spec/*`、`docs/adr/NNNN-*.md`） | 范围可判定“做/不做”；验收方式已确定 |
| 3 编码 | 最小实现；遵循第 5 节代码约定；不顺手重构 | 源码 diff | 本地可编译；无新增硬编码角色/口令 |
| 4 构建 | 后端 `mvn -DskipTests package`；前端 `npm run build`（或输出到临时目录避免污染 dist） | 构建日志、jar/dist 路径与大小 | 两者均成功；无残留未提交构建物 |
| 5 验证 | API：启动后端后跑 `node scripts/api-smoke.mjs`；UI：浏览器登录走主路径（可用 headless Chromium 截图） | 冒烟输出（通过/失败项数）、截图或页面文本摘要 | 冒烟 0 失败；受影响页面无 `pageerror`、主路径可完成 |
| 6 修复 | 按失败项定位：先看后端日志与响应体，再看 SQL/权限，最后改代码 | 修复 diff | 回到步骤 4，直到全绿；不以“重跑碰运气”收尾 |
| 7 提交 | `git status --short` → 只 `git add` 本次文件 → 提交（说明“为什么”）→ 按需推送 | commit SHA、推送状态 | 工作区除本次改动外干净；未提交密钥/配置/日志/构建物 |

文档回写：步骤 2/5/7 的结论分别落到 `spec|adr`、`verification.md`、`tasks/P0.md`。
文档与代码不一致时，以实测代码/输出为准并修正文档。

## 3. 工具链

| 环节 | 工具 | 本机事实（2026-12-08 核实） |
|---|---|---|
| 构建 | Maven 3.9+ | `mvn` 不在 PATH；实测用同工作区 `crossnet-transfer/tools/apache-maven-3.9.9/bin/mvn.cmd`，离线仓库可用 |
| 运行时 | JDK 21+ | 本机 openjdk 25.0.2；pom 目标 21 |
| 前端 | Node 24 + npm + Vite 6.4.6 | 依赖已安装；`npm run build` 输出 `frontend/dist` |
| 数据库 | MySQL 8 | 开发库由 `db-config.cmd` 注入（工作区 VM），口令不入文档 |
| API 验证 | Node 内置 fetch | `scripts/api-smoke.mjs`，35 项断言，`BASE` 环境变量可改地址 |
| UI 验证 | 浏览器 / headless Chromium（ms-playwright chromium-1248 + playwright-core） | 截图落在临时目录，不提交 |
| 版本控制 | git（HTTPS 远端 GitHub） | 本机直连 github.com:443 不通，推送需按操作者提供的 SOCKS 代理命令执行 |

UI 冒烟参考片段（Node + playwright-core，仅读取，不改应用）：

```js
// 1) 后端以 CAPTCHA_ENABLED=false 启动，便于自动化登录
// 2) 前端需用 CORS 白名单内的 origin 访问（默认 localhost:5173 / 127.0.0.1:5173 / localhost:4173）
//    否则登录接口返回 403 "Invalid CORS request"
const page = await browser.newPage()
await page.goto('http://localhost:5173/login')
await page.locator('input').nth(0).fill('admin')
await page.locator('input').nth(1).fill('admin123')
await page.getByRole('button', { name: /登\s*录/ }).click()
await page.waitForURL('**/dashboard')
```

## 4. 人工介入点

以下事项 AI 不自行决定，必须由人确认：

1. **凭据**：数据库口令、`JWT_SECRET`、生产账号密码只由人经环境变量/配置文件注入；AI 不读取、不回显、不写入仓库。
2. **数据库环境**：开发库地址与是否可在其中写入演示数据（冒烟会新增流程实例、任务日志、导出文件）。
3. **端口与进程**：8081/5173 可能被其他项目占用；改端口须同步 CORS 白名单，涉及运行环境变更时交人确认。
4. **UI 视觉验收**：AI 只能验证“可登录、主路径可达、无脚本错误”，视觉是否可接受由人判断。
5. **不可逆决策**：替换工作流引擎、引入 Quartz/XXL-Job、改表结构、改权限模型，必须先出 ADR 并获批。
6. **推送与发布**：远端不可直连时的代理命令、force push、生产发布均需人明确授权；AI 不 force push。
7. **数值结论**：冒烟项数、构建耗时等只引用实际输出；环境不具备时写“待确认”，不得推测。

## 5. 产物

| 产物 | 位置 | 说明 |
|---|---|---|
| 开发契约 | `AGENTS.md` | 入口与硬约束 |
| 本期规格 | `docs/spec/P0.md` | 范围、场景、验收、非功能 |
| 架构决策 | `docs/adr/NNNN-*.md` | 背景/决策/后果，可追溯 |
| 任务板 | `docs/tasks/P0.md` | 模块 × 状态 × 验证方式 |
| 验证记录 | `docs/verification.md` | 命令、原始结果摘要、边界与未验证项 |
| 构建物 | `backend/target/*.jar`、`frontend/dist/` | 运行时产物，gitignore，不提交 |

## 6. 边界

- 只做任务要求的事；不借机重构、不改应用代码去“配合文档”。
- 不修改 `db-config.cmd`、既有日志、构建产物；验证产生的临时文件放系统临时目录并清理。
- 冒烟测试会写入开发库数据；生产库禁止执行。
- 无自动化单元测试是当前事实：新增复杂逻辑应先补测试，再谈“已验证”。
- 浏览器验证只覆盖未登录/登录后主路径，不代替权限矩阵与并发/异常场景测试。
- 文档中的端口、表数、断言数、耗时均标注核实时间；环境变化后需重新核实。