package com.admin.module.job.service;

import com.admin.common.BizException;
import com.admin.common.JsonUtils;
import com.admin.common.PageResult;
import com.admin.module.job.entity.JobDefinition;
import com.admin.module.job.entity.JobLog;
import com.admin.module.job.handler.JobContext;
import com.admin.module.job.handler.JobHandler;
import com.admin.module.job.mapper.JobDefinitionMapper;
import com.admin.module.job.mapper.JobLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.stream.Collectors;

@Slf4j
@Service
public class JobService {

    private final JobDefinitionMapper definitionMapper;
    private final JobLogMapper logMapper;
    private final Map<String, JobHandler> handlers;
    private final ThreadPoolTaskScheduler scheduler;
    private final ThreadPoolTaskExecutor runExecutor;
    private final ThreadPoolTaskExecutor shardExecutor;
    private final Map<Long, ScheduledFuture<?>> futures = new ConcurrentHashMap<>();

    public JobService(JobDefinitionMapper definitionMapper,
                      JobLogMapper logMapper,
                      List<JobHandler> handlerList,
                      @Qualifier("jobScheduler") ThreadPoolTaskScheduler scheduler,
                      @Qualifier("jobRunExecutor") ThreadPoolTaskExecutor runExecutor,
                      @Qualifier("jobShardExecutor") ThreadPoolTaskExecutor shardExecutor) {
        this.definitionMapper = definitionMapper;
        this.logMapper = logMapper;
        this.handlers = handlerList.stream().collect(Collectors.toMap(JobHandler::key, h -> h, (a, b) -> a));
        this.scheduler = scheduler;
        this.runExecutor = runExecutor;
        this.shardExecutor = shardExecutor;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initSchedule() {
        List<JobDefinition> enabled = definitionMapper.selectList(Wrappers.<JobDefinition>lambdaQuery()
                .eq(JobDefinition::getStatus, 1));
        for (JobDefinition definition : enabled) {
            try {
                schedule(definition);
            } catch (Exception e) {
                log.warn("Schedule job [{}] failed: {}", definition.getName(), e.getMessage());
            }
        }
        log.info("Job scheduler initialized, {} enabled job(s)", enabled.size());
    }

    public PageResult<JobDefinition> page(String keyword, Integer status, long page, long size) {
        LambdaQueryWrapper<JobDefinition> qw = Wrappers.<JobDefinition>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(JobDefinition::getName, keyword).or().like(JobDefinition::getHandler, keyword));
        }
        if (status != null) {
            qw.eq(JobDefinition::getStatus, status);
        }
        qw.orderByDesc(JobDefinition::getId);
        Page<JobDefinition> result = definitionMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public synchronized void save(JobDefinition definition) {
        validate(definition);
        if (definition.getId() == null) {
            definitionMapper.insert(definition);
        } else {
            if (definitionMapper.selectById(definition.getId()) == null) {
                throw new BizException("任务不存在");
            }
            definitionMapper.updateById(definition);
        }
        JobDefinition saved = definitionMapper.selectById(definition.getId());
        if (saved != null && saved.getStatus() != null && saved.getStatus() == 1) {
            schedule(saved);
        } else {
            cancelSchedule(saved == null ? definition.getId() : saved.getId());
        }
    }

    public synchronized void changeStatus(Long id, Integer status) {
        JobDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException("任务不存在");
        }
        definition.setStatus(status);
        definitionMapper.updateById(definition);
        if (status != null && status == 1) {
            schedule(definition);
        } else {
            cancelSchedule(id);
        }
    }

    public synchronized void delete(List<Long> ids) {
        for (Long id : ids) {
            cancelSchedule(id);
        }
        definitionMapper.deleteBatchIds(ids);
    }

    public void trigger(Long id) {
        JobDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException("任务不存在");
        }
        runExecutor.execute(() -> run(id, "MANUAL"));
    }

    private void validate(JobDefinition definition) {
        if (!StringUtils.hasText(definition.getName())) {
            throw new BizException("任务名称不能为空");
        }
        if (!StringUtils.hasText(definition.getHandler()) || !handlers.containsKey(definition.getHandler())) {
            throw new BizException("请选择有效的任务处理器");
        }
        if (!StringUtils.hasText(definition.getCron()) || !CronExpression.isValidExpression(definition.getCron())) {
            throw new BizException("Cron 表达式无效（秒 分 时 日 月 周，例如 0 0/5 * * * ?）");
        }
        if (definition.getShardTotal() == null || definition.getShardTotal() < 1 || definition.getShardTotal() > 64) {
            throw new BizException("分片数需在 1-64 之间");
        }
        if (definition.getRetryTimes() == null || definition.getRetryTimes() < 0 || definition.getRetryTimes() > 5) {
            throw new BizException("重试次数需在 0-5 之间");
        }
        if (definition.getStatus() == null) {
            definition.setStatus(0);
        }
        if (StringUtils.hasText(definition.getParams())) {
            JsonUtils.toMap(definition.getParams());
        } else {
            definition.setParams("{}");
        }
    }

    private synchronized void schedule(JobDefinition definition) {
        cancelSchedule(definition.getId());
        if (definition.getStatus() == null || definition.getStatus() != 1) {
            return;
        }
        Long jobId = definition.getId();
        ScheduledFuture<?> future = scheduler.schedule(
                () -> runExecutor.execute(() -> run(jobId, "CRON")),
                new CronTrigger(definition.getCron()));
        futures.put(jobId, future);
    }

    private synchronized void cancelSchedule(Long jobId) {
        ScheduledFuture<?> future = futures.remove(jobId);
        if (future != null) {
            future.cancel(false);
        }
    }

    private void run(Long jobId, String triggerType) {
        JobDefinition definition = definitionMapper.selectById(jobId);
        if (definition == null) {
            return;
        }
        JobLog jobLog = new JobLog();
        jobLog.setJobId(definition.getId());
        jobLog.setJobName(definition.getName());
        jobLog.setTriggerType(triggerType);
        jobLog.setStatus("RUNNING");
        jobLog.setMessage("");
        jobLog.setStartTime(LocalDateTime.now());
        logMapper.insert(jobLog);

        long start = System.currentTimeMillis();
        StringBuffer message = new StringBuffer();
        boolean success = false;
        int retry = definition.getRetryTimes() == null ? 0 : definition.getRetryTimes();
        for (int attempt = 1; attempt <= retry + 1 && !success; attempt++) {
            if (attempt > 1) {
                message.append("—— 第 ").append(attempt).append(" 次重试 ——\n");
            }
            try {
                execute(definition, message);
                success = true;
            } catch (Exception e) {
                message.append("执行失败：").append(e.getMessage()).append('\n');
            }
        }
        jobLog.setStatus(success ? "SUCCESS" : "FAIL");
        jobLog.setEndTime(LocalDateTime.now());
        jobLog.setDuration(System.currentTimeMillis() - start);
        String text = message.toString();
        jobLog.setMessage(text.length() > 60000 ? text.substring(0, 60000) + "..." : text);
        logMapper.updateById(jobLog);
    }

    private void execute(JobDefinition definition, StringBuffer message) throws Exception {
        JobHandler handler = handlers.get(definition.getHandler());
        if (handler == null) {
            throw new BizException("未找到任务处理器：" + definition.getHandler());
        }
        Map<String, Object> params = JsonUtils.toMap(definition.getParams());
        int shardTotal = definition.getShardTotal() == null ? 1 : definition.getShardTotal();
        if (shardTotal <= 1) {
            handler.execute(new JobContext(definition.getId(), definition.getName(), params, 0, 1,
                    msg -> appendLine(message, msg)));
            return;
        }
        List<String> errors = java.util.Collections.synchronizedList(new ArrayList<>());
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (int i = 0; i < shardTotal; i++) {
            int index = i;
            futures.add(CompletableFuture.runAsync(() -> {
                try {
                    handler.execute(new JobContext(definition.getId(), definition.getName(), params,
                            index, shardTotal, msg -> appendLine(message, msg)));
                } catch (Exception e) {
                    errors.add("分片 " + (index + 1) + " 失败：" + e.getMessage());
                    appendLine(message, "分片 " + (index + 1) + " 失败：" + e.getMessage());
                }
            }, shardExecutor));
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        if (!errors.isEmpty()) {
            throw new BizException(String.join("；", errors));
        }
    }

    private void appendLine(StringBuffer message, String msg) {
        synchronized (message) {
            message.append(msg).append(System.lineSeparator());
        }
    }

    public PageResult<JobLog> logPage(Long jobId, String keyword, String status, long page, long size) {
        LambdaQueryWrapper<JobLog> qw = Wrappers.<JobLog>lambdaQuery();
        if (jobId != null) {
            qw.eq(JobLog::getJobId, jobId);
        }
        if (StringUtils.hasText(keyword)) {
            qw.like(JobLog::getJobName, keyword);
        }
        if (StringUtils.hasText(status)) {
            qw.eq(JobLog::getStatus, status);
        }
        qw.orderByDesc(JobLog::getId);
        Page<JobLog> result = logMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public List<Map<String, String>> handlerInfo() {
        List<Map<String, String>> result = new ArrayList<>();
        for (JobHandler handler : handlers.values()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("key", handler.key());
            item.put("description", handler.description());
            result.add(item);
        }
        return result;
    }

    public long todayRunCount() {
        return logMapper.selectCount(Wrappers.<JobLog>lambdaQuery()
                .ge(JobLog::getStartTime, LocalDateTime.now().withHour(0).withMinute(0).withSecond(0)));
    }

    public long todayFailCount() {
        return logMapper.selectCount(Wrappers.<JobLog>lambdaQuery()
                .eq(JobLog::getStatus, "FAIL")
                .ge(JobLog::getStartTime, LocalDateTime.now().withHour(0).withMinute(0).withSecond(0)));
    }
}