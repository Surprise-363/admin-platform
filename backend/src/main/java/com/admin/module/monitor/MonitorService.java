package com.admin.module.monitor;

import com.admin.module.job.service.JobService;
import com.admin.module.system.entity.SysDept;
import com.admin.module.system.entity.SysLoginLog;
import com.admin.module.system.entity.SysNotice;
import com.admin.module.system.entity.SysOperLog;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.mapper.SysDeptMapper;
import com.admin.module.system.mapper.SysLoginLogMapper;
import com.admin.module.system.mapper.SysNoticeMapper;
import com.admin.module.system.mapper.SysOperLogMapper;
import com.admin.module.system.mapper.SysRoleMapper;
import com.admin.module.system.mapper.SysUserMapper;
import com.admin.module.workflow.entity.WfInstance;
import com.admin.module.workflow.entity.WfTask;
import com.admin.module.workflow.mapper.WfInstanceMapper;
import com.admin.module.workflow.mapper.WfTaskMapper;
import com.admin.security.OnlineUserService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MonitorService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysDeptMapper deptMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final SysOperLogMapper operLogMapper;
    private final SysNoticeMapper noticeMapper;
    private final WfTaskMapper wfTaskMapper;
    private final WfInstanceMapper wfInstanceMapper;
    private final OnlineUserService onlineUserService;
    private final JobService jobService;
    private final JdbcTemplate jdbcTemplate;

    public Map<String, Object> dashboard() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userCount", userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()));
        data.put("roleCount", roleMapper.selectCount(Wrappers.<SysRole>lambdaQuery()));
        data.put("deptCount", deptMapper.selectCount(Wrappers.<SysDept>lambdaQuery()));
        data.put("onlineCount", onlineUserService.list().size());
        data.put("pendingTaskCount", wfTaskMapper.selectCount(Wrappers.<WfTask>lambdaQuery()
                .eq(WfTask::getStatus, "PENDING")));
        data.put("runningInstanceCount", wfInstanceMapper.selectCount(Wrappers.<WfInstance>lambdaQuery()
                .eq(WfInstance::getStatus, "RUNNING")));
        data.put("todayLogins", loginLogMapper.selectCount(Wrappers.<SysLoginLog>lambdaQuery()
                .eq(SysLoginLog::getStatus, 1).ge(SysLoginLog::getCreateTime, todayStart)));
        data.put("todayJobRuns", jobService.todayRunCount());
        data.put("todayJobFails", jobService.todayFailCount());
        data.put("loginTrend", loginTrend());
        data.put("recentOperLogs", operLogMapper.selectList(Wrappers.<SysOperLog>lambdaQuery()
                .orderByDesc(SysOperLog::getId).last("limit 6")));
        data.put("recentLoginLogs", loginLogMapper.selectList(Wrappers.<SysLoginLog>lambdaQuery()
                .orderByDesc(SysLoginLog::getId).last("limit 6")));
        data.put("notices", noticeMapper.selectList(Wrappers.<SysNotice>lambdaQuery()
                .eq(SysNotice::getStatus, 1).orderByDesc(SysNotice::getId).last("limit 5")));
        return data;
    }

    private List<Map<String, Object>> loginTrend() {
        LocalDate start = LocalDate.now().minusDays(6);
        QueryWrapper<SysLoginLog> qw = new QueryWrapper<>();
        qw.select("DATE_FORMAT(create_time, '%Y-%m-%d') AS d", "COUNT(*) AS c")
                .eq("status", 1)
                .ge("create_time", start.atStartOfDay())
                .groupBy("DATE_FORMAT(create_time, '%Y-%m-%d')");
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : loginLogMapper.selectMaps(qw)) {
            counts.put(String.valueOf(row.get("d")), ((Number) row.get("c")).longValue());
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        for (int i = 0; i < 7; i++) {
            LocalDate day = start.plusDays(i);
            String key = day.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            trend.add(Map.of("date", day.format(fmt), "count", counts.getOrDefault(key, 0L)));
        }
        return trend;
    }

    public String databaseStatus() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return "UP";
        } catch (Exception e) {
            return "DOWN";
        }
    }

    public Map<String, Object> server() {
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("osName", System.getProperty("os.name"));
        data.put("osArch", System.getProperty("os.arch"));
        data.put("javaVersion", System.getProperty("java.version"));
        data.put("javaHome", System.getProperty("java.home"));
        data.put("serverTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        data.put("uptimeMillis", runtime.getUptime());
        data.put("startTime", new java.util.Date(runtime.getStartTime()).toInstant()
                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        data.put("processors", Runtime.getRuntime().availableProcessors());
        data.put("threadCount", threads.getThreadCount());

        Map<String, Object> heap = new LinkedHashMap<>();
        long heapUsed = memory.getHeapMemoryUsage().getUsed();
        long heapMax = memory.getHeapMemoryUsage().getMax();
        heap.put("used", heapUsed);
        heap.put("max", heapMax);
        heap.put("percent", heapMax > 0 ? Math.round(heapUsed * 1000.0 / heapMax) / 10.0 : 0);
        data.put("heap", heap);

        Runtime rt = Runtime.getRuntime();
        Map<String, Object> jvmMemory = new LinkedHashMap<>();
        long totalMemory = rt.totalMemory();
        long freeMemory = rt.freeMemory();
        jvmMemory.put("total", totalMemory);
        jvmMemory.put("used", totalMemory - freeMemory);
        jvmMemory.put("free", freeMemory);
        jvmMemory.put("max", rt.maxMemory());
        data.put("jvmMemory", jvmMemory);

        try {
            java.lang.management.OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
            if (osBean instanceof com.sun.management.OperatingSystemMXBean sunOs) {
                data.put("physicalTotal", sunOs.getTotalMemorySize());
                data.put("physicalFree", sunOs.getFreeMemorySize());
                double load = sunOs.getCpuLoad();
                data.put("cpuLoad", load < 0 ? null : Math.round(load * 1000) / 10.0);
            }
        } catch (Throwable ignored) {
        }

        File disk = new File(".").getAbsoluteFile();
        while (disk.getParentFile() != null) {
            disk = disk.getParentFile();
        }
        Map<String, Object> diskInfo = new LinkedHashMap<>();
        diskInfo.put("path", disk.getAbsolutePath());
        diskInfo.put("total", disk.getTotalSpace());
        diskInfo.put("free", disk.getUsableSpace());
        diskInfo.put("percent", disk.getTotalSpace() > 0
                ? Math.round((disk.getTotalSpace() - disk.getUsableSpace()) * 1000.0 / disk.getTotalSpace()) / 10.0
                : 0);
        data.put("disk", diskInfo);

        String dbStatus;
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            dbStatus = "UP";
        } catch (Exception e) {
            dbStatus = "DOWN";
        }
        data.put("database", dbStatus);
        return data;
    }
}