# 通用后台管理系统（admin-platform）

一个可直接二次开发的后台管理平台底座，内置 **RBAC 权限、动态菜单、自研工作流、任务调度、数据批处理（Excel 导入导出）、操作/登录日志、服务监控** 等通用能力。业务系统只需在其上追加模块。

- 后端：Spring Boot 3.5.3 + MyBatis-Plus + Spring Security + JWT + EasyExcel
- 前端：Vue 3 + Vite + TypeScript + Element Plus + Pinia + ECharts
- 数据库：MySQL 8.x（开发示例连接 `127.0.0.1:3306`，库名 `admin_platform`，首次启动自动建表并初始化数据）

## 一、快速启动

### 1. 准备数据库
确保 MySQL 8 可访问。连接参数通过环境变量或 `db-config.cmd` 注入（复制 `db-config.sample.cmd` 为 `db-config.cmd` 后填写，该文件已被 `.gitignore` 排除）：

```
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=admin_platform
DB_USER=root
DB_PASSWORD=your-db-password
```

库不存在会自动创建；`schema.sql` / `data.sql` 每次启动幂等执行（`CREATE TABLE IF NOT EXISTS` + `INSERT IGNORE`）。

### 2. 启动后端（端口 8081）

```bat
rem 构建（JDK 21+，需 Maven 3.9+）
cd backend
mvn -DskipTests package
cd ..
start-backend.cmd
```

> 8081 端口用于避免与同工作区 crossnet-transfer（8080）冲突。

### 3. 启动前端（端口 5173）

```bat
start-frontend.cmd
```

浏览器访问 http://127.0.0.1:5173 。

### 4. 内置账号（初始密码均为 admin123）

| 账号 | 姓名 | 角色 | 说明 |
|---|---|---|---|
| admin | 管理员 | 超级管理员 | 全部权限 |
| zhangsan | 张三 | 部门经理 | 示例流程第一审批节点 |
| lisi | 李四 | 人事专员 | 请假天数 > 3 时的复核节点 |
| wangwu | 王五 | 普通员工 | 用于发起示例流程 |

登录验证码默认开启（`CAPTCHA_ENABLED=false` 可关闭，便于自动化测试）。

## 二、功能清单

| 模块 | 能力 |
|---|---|
| 认证 | 图片验证码、JWT 访问令牌 + 刷新令牌、退出黑名单、在线用户、强制下线、修改密码 |
| 权限 | 用户/角色/菜单（目录、菜单、按钮）、部门树、角色分配菜单、按钮级权限指令 `v-perm` |
| 数据权限 | 全部 / 本部门 / 本部门及以下 / 仅本人（作用于用户列表与导出） |
| 系统配置 | 字典、参数、通知公告、文件上传下载、操作日志（AOP 自动记录）、登录日志 |
| 工作流 | 流程定义（表单设计 + 节点式流程设计）、发起、待办/已办、同意/驳回/转办/加签/撤回、抄送已读、流程监控与时间线 |
| 任务调度 | 任务定义、Cron 调度、分片执行、失败重试、手动触发、启停、执行日志 |
| 数据批处理 | 用户 Excel 导入（校验 + 错误行报告）、异步导出、导入模板、任务中心自动刷新 |
| 监控 | 仪表盘统计与登录趋势、JVM/磁盘/CPU/数据库健康、最近操作与登录 |

## 三、关键设计

### 1. 工作流引擎（自研、表驱动）

- 定义：`wf_definition` 保存表单字段 `formConfig` 与节点 `nodeConfig`（JSON），发布后才可发起。
- 实例：发起时**快照**节点配置到 `wf_instance.node_config`，后续修改定义不影响运行中实例。
- 节点类型：`start` / `approval` / `cc` / `end`，按数组顺序执行。
- 审批人：按用户或角色解析；审批方式 `OR`（或签，任一人同意即过，其余任务取消）、`ALL`（会签，全部同意才过）。
- 条件：审批节点可配置表达式，不满足自动跳过并留痕（`SKIP`）。支持 `> >= < <= == != && || !` 与括号、字符串、数字、布尔、字段名，例如 `days > 3`、`amount >= 10000 && dept == '财务部'`。求值器为自研递归下降解析，**不执行任意方法调用**。
- 操作：同意、驳回（流程终止）、转办、加签、发起人撤回/管理员终止、抄送标记已读。
- 记录：所有动作写入 `wf_record`，实例详情页以时间线展示。

### 2. 任务调度

- 调度基于 Spring `ThreadPoolTaskScheduler` + 6 段 Cron（秒 分 时 日 月 周），任务定义存库，启动时自动装载启用任务，单机模式。
- 处理器接口 `JobHandler`，参数以 JSON 存于任务定义，内置：
  - `demo`：演示分片/失败重试（`failRate` 0~1）
  - `http`：`{"url","method","body","timeoutSeconds"}`
  - `sql`：`{"sql"}`（仅管理员可配置，请谨慎）
- 分片并发执行；失败按 `retryTimes` 整轮重试；每次执行落 `job_log`（含分片输出）。
- 扩展新处理器：实现 `JobHandler` 并注册为 Spring Bean 即可，前端下拉自动出现。

### 3. 数据批处理

- 导入模板列：`用户名 | 昵称 | 部门名称 | 手机号 | 邮箱`。
- 校验：用户名必填且在文件内/系统内唯一；部门名称必须存在；默认密码取参数 `sys.user.initPassword`（默认 admin123），默认角色 `staff`。
- 异步执行，任务状态 `PENDING / RUNNING / SUCCESS / PARTIAL / FAIL`，失败行生成错误报告 Excel 可下载。
- 导出遵循当前用户数据权限，异步生成结果文件。

### 4. 安全

- 无状态鉴权，JWT 中携带权限点；接口使用 `@PreAuthorize("hasAuthority('...')")`。
- 密码 BCrypt 存储；验证码 5 分钟有效；登录成功/失败均记录日志。
- 文件下载做工作区路径校验；导入文件仅接受 Excel。
- **生产部署前必须修改**：`JWT_SECRET`、数据库口令、admin 初始密码；按需关闭验证码或接入企业 SSO。

## 四、目录结构

```
admin-platform/
├─ backend/                 Spring Boot 后端（8081）
│  ├─ src/main/java/com/admin/
│  │  ├─ common/            统一返回、异常、JSON、操作日志注解
│  │  ├─ config/            安全、MyBatis-Plus、Jackson、线程池
│  │  ├─ security/          JWT、在线用户、验证码
│  │  ├─ module/system/     认证、用户、角色、菜单、部门、字典、参数、公告、文件、日志
│  │  ├─ module/workflow/   流程定义/实例/任务/记录/抄送 + 条件求值器
│  │  ├─ module/job/        调度任务、处理器、执行日志
│  │  ├─ module/data/       异步导入导出
│  │  ├─ module/monitor/    仪表盘与服务监控
│  │  └─ init/              首次启动初始化账号/示例流程/示例任务
│  └─ src/main/resources/db/schema.sql, data.sql
├─ frontend/                Vue3 前端（5173）
│  └─ src/views/            登录、仪表盘、系统管理、工作流、调度、批处理、监控
├─ scripts/
│  ├─ api-smoke.mjs         35 项接口冒烟（登录/权限/审批全链路/调度/导出/监控）
│  └─ import-test.xlsx      导入测试样例（1 成功 2 失败）
├─ start-backend.cmd / start-frontend.cmd
└─ db-config.sample.cmd
```

## 五、接口快速验证

启动后端后（为便于自动化，建议 `CAPTCHA_ENABLED=false`）：

```bat
node scripts\api-smoke.mjs
```

覆盖：登录与 403 权限拦截、5 天请假全链路（经理→人事→抄送）、2 天请假跳过复核、驳回/撤回/加签/转办、调度分片执行、用户导出、监控统计。

## 六、已知边界

- 在线用户、令牌黑名单为单节点内存存储，多实例部署需替换为 Redis。
- 调度为单机模式，集群部署建议替换为 Quartz 集群 / XXL-Job。
- 导入按部门名称匹配，部门重名时取第一个；导入并发创建，失败行不影响成功行。
- 条件表达式不支持函数调用与嵌套字段，仅满足常用审批跳转场景。
- 流程实例无版本号字段，修改定义不影响历史实例（节点已快照），但无法按版本回溯定义内容。
- 前端为单页应用，生产部署需 nginx 配置 history 路由回退（`try_files $uri /index.html`）。

## 七、开发与文档

AI 代理与开发者请先读 `AGENTS.md`（入口、命令、约定、生产注意），再按索引阅读：

- `docs/AI_NATIVE.md` — AI-native 开发闭环、工具链、人工介入点与边界
- `docs/spec/P0.md` — 本期范围、场景、验收标准与非功能要求
- `docs/adr/` — 自研工作流、单机调度/批处理、RBAC 与数据权限（背景/决策/后果）
- `docs/tasks/P0.md` — 任务表与待补验证清单
- `docs/verification.md` — 最近一次构建、API 冒烟、浏览器验证的命令与结果