package com.admin.module.system.controller;

import com.admin.common.R;
import com.admin.security.OnlineUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system/online")
@RequiredArgsConstructor
public class OnlineController {

    private final OnlineUserService onlineUserService;

    @GetMapping
    @PreAuthorize("hasAuthority('system:online:list')")
    public R<List<OnlineUserService.OnlineUser>> list() {
        return R.ok(onlineUserService.list());
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasAuthority('system:online:kick')")
    public R<Void> kick(@PathVariable Long userId) {
        onlineUserService.kick(userId);
        return R.ok();
    }
}