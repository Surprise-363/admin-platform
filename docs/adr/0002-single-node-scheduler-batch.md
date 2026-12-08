# ADR 0002：单机调度与单机批处理（不引入 Quartz 集群 / XXL-Job）

- 状态：已采纳
- 日期：2026-12-07（代码事实核实 2026-12-08）
- 关联：`JobService`、`JobHandler`（demo/http/sql）、`AsyncTaskService`、`AsyncConfig`、表 `job_definition/job_log/sys_async_task`

## 背景

平台需要“定期任务 + 可手动触发 + 执行日志 + 失败重试”，以及“Excel 导入/导出不阻塞请求”。
目标是单节点部署、零额外中间件（无 Redis、无 ZooKeeper、无独立调度服务），中小规模即可。
备选方案：Spring `@Scheduled` 硬编码、Quartz（含集群模式）、XXL-Job、自研注册表 + `ThreadPoolTaskScheduler`。

## 决策

1. 调度基于 Spring `ThreadPoolTaskScheduler` + `CronTrigger`（6 段：秒 分 时 日 月 周），任务定义存
   `job_definition`，应用就绪（`ApplicationReadyEvent`）时装载 `status=1` 的任务；支持启停与手动触发。
2. 执行模型：`JobHandler` 接口（Spring Bean 即处理器，前端下拉自动出现）；参数 JSON 存任务定义；
   分片通过独立线程池并发（当前示例 2 分片），失败按 `retryTimes` **整轮**重试；
   每次执行落 `job_log`（状态、耗时、分片输出，超长截断）。
3. 内置处理器：`demo`（分片与失败率演示）、`http`（URL/方法/体/超时）、`sql`（仅管理员，谨慎使用）。
4. 批处理：导入/导出走异步服务 + `sys_async_task` 落库（`PENDING/RUNNING/SUCCESS/PARTIAL/FAIL`），
   前端任务中心轮询；导入逐行校验（用户名唯一、部门存在），失败行生成错误报告 Excel；导出按当前用户数据权限。
5. 不引入 Quartz/XXL-Job/消息队列；不在业务代码散落 `@Scheduled`。

## 后果

正向：

- 零中间件依赖，启动即用；任务定义与日志全在库中，可审计、可手工触发复现。
- 新处理器只需实现 `JobHandler` 并注册为 Bean，扩展成本低。
- 异步任务状态可查询，导入失败不阻塞成功行。

代价与限制（边界）：

- **单实例**：多节点会重复触发；无分布式锁、无故障转移、无执行中任务的持久化恢复（重启即在途任务丢失）。
- 依赖应用进程存活；进程停机期间不补跑（无 misfire 补偿语义）。
- 线程池为进程内资源，长任务会占用分片线程；`sql` 处理器可执行任意 SQL，仅管理员可用，生产建议禁用或白名单。
- 导入按部门名称匹配（重名取第一个）；并行创建，失败行与成功行互不影响；导出为全量异步文件，受数据权限约束。
- 集群化时必须替换：Quartz 集群 / XXL-Job / 调度中心 + Redis 锁，并迁移 `job_definition/job_log` 语义；
  在此之前必须在部署文档中声明“仅单实例运行”。

触发重评：需要多实例部署、任务 SLA 要求补跑/告警、任务量级超出单机线程池，或需要可视化调度运维时，
以新 ADR 决策迁移方案（含双跑过渡与回滚）。