package com.admin.module.monitor;

import com.admin.common.R;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/monitor")
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorService monitorService;

    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        return R.ok(monitorService.dashboard());
    }

    @GetMapping("/health")
    public R<Map<String, Object>> health() {
        return R.ok(Map.of("status", monitorService.databaseStatus()));
    }

    @GetMapping("/server")
    @PreAuthorize("hasAuthority('monitor:server')")
    public R<Map<String, Object>> server() {
        return R.ok(monitorService.server());
    }
}