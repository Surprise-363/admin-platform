package com.admin.module.job.controller;

import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.job.entity.JobDefinition;
import com.admin.module.job.entity.JobLog;
import com.admin.module.job.service.JobService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/job")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    @GetMapping("/definitions")
    @PreAuthorize("hasAuthority('job:list')")
    public R<PageResult<JobDefinition>> page(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        return R.ok(jobService.page(keyword, status, page, size));
    }

    @GetMapping("/definitions/handlers")
    @PreAuthorize("hasAnyAuthority('job:list','job:add','job:edit')")
    public R<List<Map<String, String>>> handlers() {
        return R.ok(jobService.handlerInfo());
    }

    @PostMapping("/definitions")
    @PreAuthorize("hasAuthority('job:add')")
    @OperLog(module = "任务调度", type = "新增任务")
    public R<Void> create(@RequestBody JobDefinition definition) {
        definition.setId(null);
        jobService.save(definition);
        return R.ok();
    }

    @PutMapping("/definitions")
    @PreAuthorize("hasAuthority('job:edit')")
    @OperLog(module = "任务调度", type = "修改任务")
    public R<Void> update(@RequestBody JobDefinition definition) {
        jobService.save(definition);
        return R.ok();
    }

    @DeleteMapping("/definitions")
    @PreAuthorize("hasAuthority('job:delete')")
    @OperLog(module = "任务调度", type = "删除任务")
    public R<Void> delete(@RequestParam List<Long> ids) {
        jobService.delete(ids);
        return R.ok();
    }

    @PutMapping("/definitions/{id}/status")
    @PreAuthorize("hasAuthority('job:edit')")
    @OperLog(module = "任务调度", type = "启停任务")
    public R<Void> changeStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        jobService.changeStatus(id, body.getOrDefault("status", 0));
        return R.ok();
    }

    @PostMapping("/definitions/{id}/trigger")
    @PreAuthorize("hasAuthority('job:trigger')")
    @OperLog(module = "任务调度", type = "手动执行")
    public R<Void> trigger(@PathVariable Long id) {
        jobService.trigger(id);
        return R.ok();
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('job:log:list')")
    public R<PageResult<JobLog>> logs(@RequestParam(required = false) Long jobId,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "10") long size) {
        return R.ok(jobService.logPage(jobId, keyword, status, page, size));
    }
}