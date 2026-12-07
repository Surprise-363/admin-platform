package com.admin.module.system.controller;

import com.admin.common.R;
import com.admin.module.system.entity.SysDept;
import com.admin.module.system.entity.SysDictData;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.mapper.SysDictDataMapper;
import com.admin.module.system.service.DeptService;
import com.admin.module.system.service.RoleService;
import com.admin.module.system.service.UserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/common")
@RequiredArgsConstructor
public class CommonController {

    private final UserService userService;
    private final RoleService roleService;
    private final DeptService deptService;
    private final SysDictDataMapper dictDataMapper;

    @GetMapping("/user-options")
    public R<List<Map<String, Object>>> userOptions(@RequestParam(required = false) String keyword) {
        return R.ok(userService.options(keyword));
    }

    @GetMapping("/role-options")
    public R<List<SysRole>> roleOptions() {
        return R.ok(roleService.listAll());
    }

    @GetMapping("/dept-tree")
    public R<List<SysDept>> deptTree() {
        return R.ok(deptService.tree());
    }

    @GetMapping("/dict/{type}")
    public R<List<SysDictData>> dict(@PathVariable String type) {
        return R.ok(dictDataMapper.selectList(Wrappers.<SysDictData>lambdaQuery()
                .eq(SysDictData::getDictType, type)
                .eq(SysDictData::getStatus, 1)
                .orderByAsc(SysDictData::getSort)));
    }
}