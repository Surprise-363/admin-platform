package com.admin.module.system.service;

import com.admin.common.PageResult;
import com.admin.module.system.entity.SysLoginLog;
import com.admin.module.system.entity.SysOperLog;
import com.admin.module.system.mapper.SysLoginLogMapper;
import com.admin.module.system.mapper.SysOperLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LogService {

    private final SysOperLogMapper operLogMapper;
    private final SysLoginLogMapper loginLogMapper;

    @Async
    public void saveOper(SysOperLog log) {
        operLogMapper.insert(log);
    }

    public PageResult<SysOperLog> pageOper(String keyword, Integer status, long page, long size) {
        LambdaQueryWrapper<SysOperLog> qw = Wrappers.<SysOperLog>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysOperLog::getModule, keyword)
                    .or().like(SysOperLog::getOperName, keyword)
                    .or().like(SysOperLog::getUri, keyword));
        }
        if (status != null) {
            qw.eq(SysOperLog::getStatus, status);
        }
        qw.orderByDesc(SysOperLog::getId);
        Page<SysOperLog> result = operLogMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public PageResult<SysLoginLog> pageLogin(String keyword, Integer status, long page, long size) {
        LambdaQueryWrapper<SysLoginLog> qw = Wrappers.<SysLoginLog>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.like(SysLoginLog::getUsername, keyword);
        }
        if (status != null) {
            qw.eq(SysLoginLog::getStatus, status);
        }
        qw.orderByDesc(SysLoginLog::getId);
        Page<SysLoginLog> result = loginLogMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public void clearOper() {
        operLogMapper.delete(Wrappers.<SysOperLog>lambdaQuery());
    }

    public void clearLogin() {
        loginLogMapper.delete(Wrappers.<SysLoginLog>lambdaQuery());
    }
}