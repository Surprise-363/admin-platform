package com.admin.module.system.controller;

import com.admin.common.BizException;
import com.admin.common.OperLog;
import com.admin.common.R;
import com.admin.module.system.entity.SysDept;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.mapper.SysDeptMapper;
import com.admin.module.system.mapper.SysUserMapper;
import com.admin.module.system.service.DeptService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system/depts")
@RequiredArgsConstructor
public class DeptController {

    private final DeptService deptService;
    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;

    @GetMapping("/tree")
    @PreAuthorize("hasAnyAuthority('system:dept:list','system:user:list','system:user:add','system:user:edit')")
    public R<List<SysDept>> tree() {
        return R.ok(deptService.tree());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dept:list')")
    public R<SysDept> detail(@PathVariable Long id) {
        return R.ok(deptMapper.selectById(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:dept:add')")
    @OperLog(module = "部门管理", type = "新增")
    public R<Void> create(@RequestBody SysDept dept) {
        normalize(dept);
        deptMapper.insert(dept);
        return R.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "部门管理", type = "修改")
    public R<Void> update(@RequestBody SysDept dept) {
        if (dept.getId() != null && dept.getId().equals(dept.getParentId())) {
            throw new BizException("上级部门不能是自己");
        }
        normalize(dept);
        deptMapper.updateById(dept);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:dept:delete')")
    @OperLog(module = "部门管理", type = "删除")
    public R<Void> delete(@PathVariable Long id) {
        Long children = deptMapper.selectCount(Wrappers.<SysDept>lambdaQuery().eq(SysDept::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException("请先删除下级部门");
        }
        Long users = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getDeptId, id));
        if (users != null && users > 0) {
            throw new BizException("部门下存在用户，不能删除");
        }
        deptMapper.deleteById(id);
        return R.ok();
    }

    private void normalize(SysDept dept) {
        if (!StringUtils.hasText(dept.getName())) {
            throw new BizException("部门名称不能为空");
        }
        if (dept.getParentId() == null) {
            dept.setParentId(0L);
        }
        if (dept.getOrderNum() == null) {
            dept.setOrderNum(0);
        }
        if (dept.getStatus() == null) {
            dept.setStatus(1);
        }
    }
}