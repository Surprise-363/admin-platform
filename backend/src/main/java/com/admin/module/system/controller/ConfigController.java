package com.admin.module.system.controller;

import com.admin.common.BizException;
import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.system.entity.SysConfig;
import com.admin.module.system.mapper.SysConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system/configs")
@RequiredArgsConstructor
public class ConfigController {

    private final SysConfigMapper configMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('system:config:list')")
    public R<PageResult<SysConfig>> page(@RequestParam(required = false) String keyword,
                                         @RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<SysConfig> qw = Wrappers.<SysConfig>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysConfig::getName, keyword).or().like(SysConfig::getConfigKey, keyword));
        }
        qw.orderByAsc(SysConfig::getId);
        Page<SysConfig> result = configMapper.selectPage(new Page<>(page, size), qw);
        return R.ok(PageResult.of(result.getRecords(), result.getTotal()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:config:add')")
    @OperLog(module = "参数设置", type = "新增")
    public R<Void> create(@RequestBody SysConfig config) {
        check(config);
        config.setId(null);
        configMapper.insert(config);
        return R.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('system:config:edit')")
    @OperLog(module = "参数设置", type = "修改")
    public R<Void> update(@RequestBody SysConfig config) {
        check(config);
        configMapper.updateById(config);
        return R.ok();
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('system:config:delete')")
    @OperLog(module = "参数设置", type = "删除")
    public R<Void> delete(@RequestParam List<Long> ids) {
        configMapper.deleteBatchIds(ids);
        return R.ok();
    }

    private void check(SysConfig config) {
        if (!StringUtils.hasText(config.getName()) || !StringUtils.hasText(config.getConfigKey())) {
            throw new BizException("参数名称和键名不能为空");
        }
        SysConfig same = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, config.getConfigKey()));
        if (same != null && !same.getId().equals(config.getId())) {
            throw new BizException("参数键名已存在");
        }
    }
}