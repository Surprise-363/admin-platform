# AGENTS.md — admin-platform 开发契约

AI 代理与开发者进入本仓库的第一入口。改动前先读本文件，再按“文档索引”读对应文档。
事实基线：2026-12-08 核实（HEAD `5c7d889`，端口 8081/5173，35 项 API 冒烟实测通过）。

## 1. 项目定位

通用后台管理平台底座（Spring Boot + Vue3），内置认证、RBAC、动态菜单、自研工作流、任务调度、
数据批处理（Excel 导入导出）、日志与监控；业务系统只在其上追加模块。

- 形态：前后端分离 SPA；后端 `:8081`，前端 `:5173`（Vite 代理 `/api`、`/actuator` 到 8081）。
- 数据：MySQL 8，库名 `admin_platform`；连接参数经环境变量或 `db-config.cmd` 注入（不入库、不提交）。
- 初始化：`schema.sql` / `data.sql` 每次启动幂等执行（`CREATE TABLE IF NOT EXISTS` + `INSERT IGNORE`），
  空库时由 `DataInitializer` 创建内置账号、请假流程与示例任务。

## 2. 技术栈与目录

| 层 | 事实（来自 pom.xml / package.json） |
|---|---|
| 后端 | Spring Boot 3.5.3、Java 21、MyBatis-Plus 3.5.12、Spring Security、JJWT 0.12.6、EasyExcel 4.0.3、Lombok 1.18.42、Actuator |
| 前端 | Vue 3.5、Vite 6、TypeScript 5.7（仅类型，无 vue-tsc 构建）、Element Plus 2.9、Pinia 2.3、Vue Router 4.5、ECharts 5.5、axios |
| 数据库 | MySQL 8（20 张表：sys_* 13、wf_* 5、job_* 2） |

```
admin-platform/
├─ backend/
│  ├─ src/main/java/com/admin/
│  │  ├─ common/         R、PageResult、BizException、GlobalExceptionHandler、@OperLog、IpUtils、JsonUtils
│  │  ├─ config/         SecurityConfig、MybatisPlusConfig、JacksonConfig、AsyncConfig（调度/分片线程池）
│  │  ├─ security/       JwtUtil、JwtAuthFilter、CaptchaService、OnlineUserService、SecurityUtils
│  │  ├─ module/system/  auth/user/role/menu/dept/dict/config/notice/file/log/online
│  │  ├─ module/workflow/ definition/instance/task/record/cc + ConditionEvaluator（递归下降求值）
│  │  ├─ module/job/     JobDefinition/JobLog、JobService、handler/{demo,http,sql}
│  │  ├─ module/data/    DataController、AsyncTaskService（导入/导出/模板）
│  │  ├─ module/monitor/ 仪表盘统计、服务监控
│  │  └─ init/           DataInitializer（空库种子）
│  └─ src/main/resources/{application.yml, db/schema.sql, db/data.sql}
├─ frontend/src/         api/request.ts、stores/user.ts、directive/perm.ts、router（菜单动态注册）、views/*
├─ scripts/api-smoke.mjs 35 项接口冒烟；import-test.xlsx 导入样例（1 成功 2 失败）
├─ start-backend.cmd / start-frontend.cmd / db-config.sample.cmd
└─ docs/                 AI_NATIVE / spec / adr / tasks / verification
```

状态：后端 100 个 Java 源文件；**无自动化单元测试**（`backend/src/test` 不存在，前端无 test 脚本），
当前验证基线是 `scripts/api-smoke.mjs` + 浏览器冒烟。

## 3. 构建 / 启动 / 验证命令

```bat
rem 0) 首次：数据库配置（口令只放这里，已被 .gitignore 忽略）
copy db-config.sample.cmd db-config.cmd

rem 1) 后端构建（JDK 21+，Maven 3.9+）
cd backend && mvn -DskipTests package && cd ..

rem 2) 启动（后端读取 db-config.cmd；jar 不存在会报错退出）
start-backend.cmd
start-frontend.cmd

rem 3) API 冒烟（需后端已启动；建议 CAPTCHA_ENABLED=false 便于自动化）
node scripts\api-smoke.mjs

rem 4) 前端生产构建（产物 frontend/dist，已 gitignore）
cd frontend && npm install && npm run build
```

- 本机注意：`mvn` 不在 PATH。实测使用 `D:\Qoder 工作区\crossnet-transfer\tools\apache-maven-3.9.9\bin\mvn.cmd`；
  换机请安装 Maven 3.9+ 并以 `mvn -v` 自检。
- 本机 JDK 为 25，pom 以 `java.version=21` 编译（release 21），运行兼容。
- 5173 与同工作区 crossnet-transfer 前端共用，实测可能被占用；换端口启动时必须同步
  `app.cors-origins`（见“生产注意”），否则登录接口返回 403 `Invalid CORS request`。
- `CAPTCHA_ENABLED=false` 只影响后端校验；生产保持开启。

## 4. 核心模块

| 模块 | 关键事实 |
|---|---|
| 认证 | 图片验证码、JWT access(120min)+refresh(7d)、退出黑名单、在线用户/强制下线、改密；`POST /api/auth/login|refresh|me|logout` |
| RBAC | 用户/角色/菜单（目录/菜单/按钮）/部门树；角色分配菜单；权限点 58 个（admin 实测） |
| 数据权限 | 角色 `dataScope`：1 全部 / 2 本部门 / 3 本部门及以下 / 4 仅本人；多角色取最小值（最宽）；无角色回退 4；作用于用户分页与导出 |
| 工作流 | 定义 JSON（formConfig/nodeConfig）→ 发布 → 发起时快照节点；节点 start/approval/cc/end 顺序执行；OR/ALL 审批；条件跳过留痕 SKIP；同意/驳回/转办/加签/撤回/终止/抄送已读；动作全量落 `wf_record` |
| 调度 | `ThreadPoolTaskScheduler` + 6 段 Cron、存库、启动装载启用任务、分片线程池并发、整轮重试、手动触发、`job_log` 记录分片输出；处理器 `demo/http/sql`（sql 仅管理员） |
| 批处理 | 用户导入（模板 5 列、文件内+系统内唯一、部门必须存在、默认密码取 `sys.user.initPassword`）、错误行报告、异步导出（遵循数据权限）、任务中心 |
| 监控 | 仪表盘统计与 7 天登录趋势、JVM/磁盘/CPU/DB 健康、最近操作与登录 |
| 安全 | BCrypt、无状态鉴权、`@PreAuthorize("hasAuthority('...')")`、文件下载路径校验、操作日志 AOP |

## 5. 代码约定

- 统一返回 `R<T>{code,msg,data}`，成功 `code=200`（不是 0）；异常经 `GlobalExceptionHandler`，业务异常抛 `BizException`。
- 分页返回 `PageResult{records,total}`；MyBatis-Plus `LambdaQueryWrapper`，Map-underscore-to-camel-case 已开启。
- 鉴权按权限点，不硬编码角色；新增接口必须同时加 `@PreAuthorize` 与对应菜单/按钮权限数据。
- 需要审计的写操作加 `@OperLog(module="...", type="...")`，由 `OperLogAspect` 落 `sys_oper_log`。
- 工作流节点配置只通过 `WfNode/WfNodeConfig` DTO 解析；条件表达式只用 `ConditionEvaluator`，禁止引入脚本引擎。
- 前端请求统一走 `src/api/request.ts`（已解包 `code`、401 刷新/跳登录）；按钮权限用 `v-perm`；
  页面路由由 `/auth/menus` 动态注册，新页面须同时在菜单数据中登记 `component` 路径。
- 新增调度处理器：实现 `JobHandler` 并注册为 Spring Bean；不要在业务里散落 `@Scheduled`。
- 文件读写限定 `app.storage-root`（默认 `backend/storage`），该目录 gitignore，不提交、不手工改结构。

## 6. 生产注意（必须）

1. 改默认值：`JWT_SECRET`（application.yml 内置开发默认值）、数据库口令（默认空）、`admin/admin123` 等内置账号。
2. 验证码按需关闭或接企业 SSO；登录失败与成功均写日志，勿在日志输出口令/令牌。
3. `app.cors-origins` 默认仅 `localhost:5173 / 127.0.0.1:5173 / localhost:4173`；换域名/端口必须同步，否则 403。
4. 单节点限制：在线用户与令牌黑名单在内存；调度为单机（多实例会重复触发）；集群须替换 Redis / Quartz 集群或 XXL-Job。
5. 前端 history 路由需 nginx `try_files $uri /index.html`；`/api` 反代到 8081。
6. `sql` 任务处理器可执行任意 SQL，仅管理员可配；生产建议禁用或加白名单。
7. 导入按部门名称匹配（重名取第一个）；条件表达式不支持函数调用/嵌套字段；实例无定义版本号，仅靠节点快照保证运行中实例稳定。
8. `schema.sql`/`data.sql` 每次启动执行，破坏性表变更必须先出 ADR 与迁移脚本，不要只靠改初始化 SQL。

## 7. 变更协议（DoD）

1. 规格先行：行为变化先改 `docs/spec/*`；不可逆技术选择新增 `docs/adr/NNNN-*.md`。
2. 最小实现：不顺手重构无关模块；不动 `db-config.cmd`、日志、构建产物。
3. 验证：构建通过 + `node scripts/api-smoke.mjs` 全绿 + 受影响页面浏览器主路径可用（记录命令与结果）。
4. 收尾：更新 `docs/tasks/P0.md` 状态与 `docs/verification.md`；提交信息说明“为什么”；
   不得提交 `db-config.cmd`、`backend/storage/`、`target/`、`dist/`、`*.log`。

## 8. 文档索引

| 文档 | 用途 |
|---|---|
| `docs/AI_NATIVE.md` | AI-native 开发闭环、工具链、人工介入点、产物与边界 |
| `docs/spec/P0.md` | 本期背景、范围（做/不做）、角色场景、验收标准、非功能要求 |
| `docs/adr/0001-workflow-engine-self-built.md` | 自研轻量工作流而非 Flowable |
| `docs/adr/0002-single-node-scheduler-batch.md` | 单机调度与批处理 |
| `docs/adr/0003-rbac-and-data-scope.md` | RBAC 与数据权限 |
| `docs/tasks/P0.md` | 任务表（模块、状态、验证方式） |
| `docs/verification.md` | 最近一次构建/冒烟/浏览器验证命令与结果、已知边界 |
| `README.md` | 面向使用者的快速启动与功能清单 |

报告纪律：只写“已运行并得到什么结果”或“仅审阅/待确认”；测试数字必须来自实际输出，不得估计。