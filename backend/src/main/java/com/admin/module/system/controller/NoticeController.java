package com.admin.module.system.controller;

import com.admin.common.BizException;
import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.system.entity.SysNotice;
import com.admin.module.system.mapper.SysNoticeMapper;
import com.admin.security.SecurityUtils;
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
@RequestMapping("/api/system/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final SysNoticeMapper noticeMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('system:notice:list')")
    public R<PageResult<SysNotice>> page(@RequestParam(required = false) String keyword,
                                         @RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<SysNotice> qw = Wrappers.<SysNotice>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.like(SysNotice::getTitle, keyword);
        }
        qw.orderByDesc(SysNotice::getId);
        Page<SysNotice> result = noticeMapper.selectPage(new Page<>(page, size), qw);
        return R.ok(PageResult.of(result.getRecords(), result.getTotal()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:notice:add')")
    @OperLog(module = "通知公告", type = "新增")
    public R<Void> create(@RequestBody SysNotice notice) {
        check(notice);
        notice.setId(null);
        notice.setCreateBy(SecurityUtils.username());
        if (notice.getStatus() == null) {
            notice.setStatus(1);
        }
        noticeMapper.insert(notice);
        return R.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('system:notice:edit')")
    @OperLog(module = "通知公告", type = "修改")
    public R<Void> update(@RequestBody SysNotice notice) {
        check(notice);
        noticeMapper.updateById(notice);
        return R.ok();
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('system:notice:delete')")
    @OperLog(module = "通知公告", type = "删除")
    public R<Void> delete(@RequestParam List<Long> ids) {
        noticeMapper.deleteBatchIds(ids);
        return R.ok();
    }

    private void check(SysNotice notice) {
        if (!StringUtils.hasText(notice.getTitle())) {
            throw new BizException("公告标题不能为空");
        }
        if (notice.getType() == null) {
            notice.setType(1);
        }
    }
}