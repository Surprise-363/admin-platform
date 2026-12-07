package com.admin.module.system.controller;

import com.admin.common.OperLog;
import com.admin.common.R;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.service.RoleService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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

@RestController
@RequestMapping("/api/system/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    @PreAuthorize("hasAuthority('system:role:list')")
    public R<Page<SysRole>> page(@RequestParam(required = false) String keyword,
                                 @RequestParam(defaultValue = "1") long page,
                                 @RequestParam(defaultValue = "10") long size) {
        return R.ok(roleService.page(keyword, page, size));
    }

    @GetMapping("/all")
    public R<List<SysRole>> all() {
        return R.ok(roleService.listAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('system:role:list','system:role:edit')")
    public R<SysRole> detail(@PathVariable Long id) {
        return R.ok(roleService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:role:add')")
    @OperLog(module = "角色管理", type = "新增")
    public R<Void> create(@RequestBody SysRole role) {
        role.setId(null);
        roleService.save(role);
        return R.ok();
    }

    @PutMapping
    @PreAuthorize("hasAnyAuthority('system:role:edit','system:role:assign')")
    @OperLog(module = "角色管理", type = "修改")
    public R<Void> update(@RequestBody SysRole role) {
        roleService.save(role);
        return R.ok();
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('system:role:delete')")
    @OperLog(module = "角色管理", type = "删除")
    public R<Void> delete(@RequestParam List<Long> ids) {
        roleService.delete(ids);
        return R.ok();
    }
}