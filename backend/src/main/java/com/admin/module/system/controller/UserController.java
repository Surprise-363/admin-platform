package com.admin.module.system.controller;

import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.service.UserService;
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
@RequestMapping("/api/system/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    @PreAuthorize("hasAuthority('system:user:list')")
    public R<PageResult<SysUser>> page(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Long deptId,
                                       @RequestParam(required = false) Integer status,
                                       @RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "10") long size) {
        return R.ok(userService.page(keyword, deptId, status, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:list')")
    public R<SysUser> detail(@PathVariable Long id) {
        return R.ok(userService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:user:add')")
    @OperLog(module = "用户管理", type = "新增")
    public R<Long> create(@RequestBody SysUser user) {
        return R.ok(userService.create(user));
    }

    @PutMapping
    @PreAuthorize("hasAuthority('system:user:edit')")
    @OperLog(module = "用户管理", type = "修改")
    public R<Void> update(@RequestBody SysUser user) {
        userService.update(user);
        return R.ok();
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('system:user:delete')")
    @OperLog(module = "用户管理", type = "删除")
    public R<Void> delete(@RequestParam List<Long> ids) {
        userService.delete(ids);
        return R.ok();
    }

    @PutMapping("/{id}/password")
    @PreAuthorize("hasAuthority('system:user:reset')")
    @OperLog(module = "用户管理", type = "重置密码")
    public R<Void> resetPassword(@PathVariable Long id, @RequestBody Map<String, String> body) {
        userService.resetPassword(id, body.get("password"));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('system:user:edit')")
    @OperLog(module = "用户管理", type = "启用停用")
    public R<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        userService.updateStatus(id, body.getOrDefault("status", 1));
        return R.ok();
    }
}