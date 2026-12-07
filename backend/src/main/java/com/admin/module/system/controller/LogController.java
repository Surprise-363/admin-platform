package com.admin.module.system.controller;

import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.system.entity.SysLoginLog;
import com.admin.module.system.entity.SysOperLog;
import com.admin.module.system.service.LogService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class LogController {

    private final LogService logService;

    @GetMapping("/oper-logs")
    @PreAuthorize("hasAuthority('system:operlog:list')")
    public R<PageResult<SysOperLog>> operLogs(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Integer status,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        return R.ok(logService.pageOper(keyword, status, page, size));
    }

    @DeleteMapping("/oper-logs")
    @PreAuthorize("hasAuthority('system:operlog:delete')")
    @OperLog(module = "操作日志", type = "清空")
    public R<Void> clearOperLogs() {
        logService.clearOper();
        return R.ok();
    }

    @GetMapping("/login-logs")
    @PreAuthorize("hasAuthority('system:loginlog:list')")
    public R<PageResult<SysLoginLog>> loginLogs(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) Integer status,
                                                @RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "10") long size) {
        return R.ok(logService.pageLogin(keyword, status, page, size));
    }
}