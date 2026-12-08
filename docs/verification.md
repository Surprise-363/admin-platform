# 验证记录（P0）

核实时间：2026-12-08 21:19–21:24（本机）
代码基线：`main` @ `5c7d889`（与 `origin/main` 同步，工作区干净时开始验证）
结论：**构建通过；API 冒烟 35/35 通过；登录→仪表盘→工作流待办浏览器主路径通过**。
未验证项与已知边界见第 6、7 节。

## 1. 环境

| 项 | 实测值 |
|---|---|
| 系统 | Windows 10.0.26300 x64（Git Bash） |
| JDK | openjdk 25.0.2（pom `java.version=21`，以 21 编译/运行兼容） |
| Maven | 3.9.9；`mvn` 不在 PATH，使用 `D:\Qoder 工作区\crossnet-transfer\tools\apache-maven-3.9.9\bin\mvn.cmd`（离线仓库命中） |
| Node / npm | Node v24.15.0 |
| 前端 | Vite 6.4.6（`frontend/package.json` 声明 `^6.0.7`） |
| 数据库 | MySQL 8，库 `admin_platform`，连接参数由本机 `db-config.cmd` 注入；**口令不在本文记录** |
| 端口 | 后端 8081；前端 5173（本次另用 4173 验证，见第 5 节） |

## 2. 构建

后端（在临时副本中构建，避免污染仓库 `target/`）：

```bash
mkdir -p /tmp/admin-build && cp -r backend/pom.xml backend/src /tmp/admin-build/
cd /tmp/admin-build && "<同工作区>/crossnet-transfer/tools/apache-maven-3.9.9/bin/mvn.cmd" -o -DskipTests package
```

结果：`BUILD SUCCESS`，`Total time: 6.214 s`，产出 `admin-platform-1.0.0.jar`（62,018,587 字节）。
说明：使用本地离线仓库（`-o`）；联网环境可直接 `mvn -DskipTests package`。

前端（输出到临时目录，避免覆盖 `frontend/dist`）：

```bash
cd frontend && npx vite build --outDir "$TEMP/admin-dist" --emptyOutDir
```

结果：`✓ built in 23.51s`；有提示 “Some chunks are larger than 500 kB after minification”（体积告警，非失败）。

## 3. 启动

```bash
# 读取 db-config.cmd 的 DB_* / SERVER_PORT，自动化验证时临时关闭验证码
java -jar backend/target/admin-platform-1.0.0.jar     # CAPTCHA_ENABLED=false
```

关键日志：

```
Tomcat started on port 8081 (http)
Started AdminApplication in 7.841 seconds
DataInitializer : Admin platform data initialized (initial password: admin123)
JobService      : Job scheduler initialized, 0 enabled job(s)
```

健康检查：

```bash
curl -s http://127.0.0.1:8081/actuator/health
# {"status":"UP",...,"db":{"status":"UP","details":{"database":"MySQL"}}}
```

注：示例调度任务种子 `status=0`（停用），因此启动装载 0 个启用任务；手动触发仍可用（见第 4 节）。

## 4. API 冒烟

```bash
node scripts/api-smoke.mjs
```

结果：`===== 结果：通过 35 项，失败 0 项 =====`（登录断言被 4 个账号复用，共 35 项）。
关键输出：

| 断言组 | 实测 |
|---|---|
| 认证与权限 | `perms=58`、菜单根节点 `roots=6`、用户分页 `total=4`、普通员工访问用户管理 `code=403` |
| 5 天请假 | 实例 APPROVED、审批记录 7 条、抄送管理员生成、经理已办可见 |
| 2 天请假 | 人事复核节点 `SKIP` 且最终 APPROVED |
| 驳回/撤回 | REJECTED / CANCELLED |
| 加签/转办 | 均成功，被加签人收到待办 |
| 调度 | 手动触发 demo，`status=SUCCESS`、`duration=712ms`、日志含 2 个分片开始/完成 |
| 导出 | 提交成功、`status=SUCCESS`、`rows=4`、`resultPath` 非空 |
| 监控 | dashboard `users=4`、server `db=UP` |

影响：冒烟会写入开发库演示数据（流程实例、`job_log`、异步任务及导出文件到 `backend/storage`）。

## 5. 浏览器验证

环境事实：本机 `5173` 已被同工作区另一项目（crossnet-transfer 前端，页面标题“跨网文件传输系统”）占用；
admin-platform 前端以 `localhost:4173` 启动（`npx vite --port 4173 --strictPort`），用 headless Chromium
（playwright-core + ms-playwright `chromium-1248`）执行：

1. 打开 `/login`，页面标题“通用后台管理系统”，验证码图与内置账号提示正常渲染；
2. 填 `admin / admin123`（后端 `CAPTCHA_ENABLED=false`）→ `POST /api/auth/login` 200 → 跳转 `/dashboard`；
3. 仪表盘显示：用户总数 4、在线 4、待办 2、运行中流程 1、今日调度 1、调度失败 0、7 天登录趋势；
4. 访问 `/workflow/todo`：布局、面包屑、表格与空态正常；`pageerror` 为空。

失败尝试（记录以备排查）：用 `http://127.0.0.1:4173` 访问时登录返回
`403 Invalid CORS request` —— 默认 `app.cors-origins` 只含 `localhost:5173 / 127.0.0.1:5173 / localhost:4173`，
origin 必须精确命中；改端口/域名时须同步该配置。

截图仅存于系统临时目录（`%TEMP%\admin-login.png`、`admin-dashboard.png`），未提交。

## 6. 未验证项（待确认）

1. **导入全链路**：`scripts/import-test.xlsx`（1 成功 2 失败）与错误报告下载未在最近一轮执行。
2. **Cron 自动触发**：示例任务默认停用，仅验证了手动触发与分片/重试路径（分片/重试由代码与日志确认）。
3. **数据权限逐档**：4 档范围仅经代码核对（`UserService.applyScope`）与 admin（全部）导出验证。
4. **强制下线、改密、验证码开启下的失败登录**未执行。
5. **字典/参数/公告/文件 CRUD** 未逐项执行。
6. **性能/并发**：未压测；冒烟含 3.5s + 2.5s 固定等待，总耗时约 10s，不代表接口性能。
7. **单元/集成测试基线**：`backend/src/test` 不存在，前端无 test 脚本；无 CI 配置（是否接入待确认）。

## 7. 已知边界（代码/文档事实）

1. 在线用户与令牌黑名单为单节点内存；调度为单机模式（多实例会重复触发）。见 ADR 0002/0003。
2. 权限点在 JWT 快照中（120 分钟），改角色后接口鉴权需重新登录才生效。
3. 工作流实例无版本号，仅节点快照保证在途稳定；条件表达式不支持函数/嵌套字段（ADR 0001）。
4. 导入按部门名称匹配（重名取第一个）；导出文件为全量异步生成。
5. `sql` 处理器仅管理员可配，可执行任意 SQL，生产建议禁用。
6. 前端为 SPA，生产需 nginx `try_files $uri /index.html`；`/api` 反代 8081。
7. CORS 白名单为开发默认值，换端口/域名必须同步；`127.0.0.1` 与 `localhost` 视为不同 origin。
8. 本机 `mvn` 不在 PATH；换机需安装 Maven 3.9+ 并自检。

## 8. 复现步骤（最短路径）

```bat
copy db-config.sample.cmd db-config.cmd        && rem 填库连接
cd backend && mvn -DskipTests package && cd ..
start-backend.cmd                               && rem 8081
set CAPTCHA_ENABLED=false                       && rem 可选，自动化登录
node scripts\api-smoke.mjs                      && rem 期望 35/35
start-frontend.cmd                              && rem 5173，若被占用改端口并同步 CORS
```

每次变更后重跑第 4 节与受影响页面的第 5 节；数字以本机实际输出为准。