package com.admin.module.system.controller;

import com.admin.common.BizException;
import com.admin.common.OperLog;
import com.admin.common.PageResult;
import com.admin.common.R;
import com.admin.module.system.entity.SysDictData;
import com.admin.module.system.entity.SysDictType;
import com.admin.module.system.mapper.SysDictDataMapper;
import com.admin.module.system.mapper.SysDictTypeMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system/dicts")
@RequiredArgsConstructor
public class DictController {

    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;

    @GetMapping("/types")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public R<PageResult<SysDictType>> typePage(@RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<SysDictType> qw = Wrappers.<SysDictType>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysDictType::getName, keyword).or().like(SysDictType::getType, keyword));
        }
        qw.orderByAsc(SysDictType::getId);
        Page<SysDictType> result = dictTypeMapper.selectPage(new Page<>(page, size), qw);
        return R.ok(PageResult.of(result.getRecords(), result.getTotal()));
    }

    @GetMapping("/types/all")
    @PreAuthorize("hasAnyAuthority('system:dict:list','system:dict:add','system:dict:edit')")
    public R<List<SysDictType>> typeAll() {
        return R.ok(dictTypeMapper.selectList(Wrappers.<SysDictType>lambdaQuery()
                .eq(SysDictType::getStatus, 1).orderByAsc(SysDictType::getId)));
    }

    @PostMapping("/types")
    @PreAuthorize("hasAuthority('system:dict:add')")
    @OperLog(module = "字典管理", type = "新增类型")
    public R<Void> createType(@RequestBody SysDictType type) {
        checkType(type);
        type.setId(null);
        dictTypeMapper.insert(type);
        return R.ok();
    }

    @PutMapping("/types")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", type = "修改类型")
    public R<Void> updateType(@RequestBody SysDictType type) {
        checkType(type);
        SysDictType existing = dictTypeMapper.selectById(type.getId());
        if (existing != null && !existing.getType().equals(type.getType())) {
            SysDictData change = new SysDictData();
            change.setDictType(type.getType());
            dictDataMapper.update(change, Wrappers.<SysDictData>lambdaUpdate()
                    .eq(SysDictData::getDictType, existing.getType()));
        }
        dictTypeMapper.updateById(type);
        return R.ok();
    }

    @DeleteMapping("/types/{id}")
    @PreAuthorize("hasAuthority('system:dict:delete')")
    @OperLog(module = "字典管理", type = "删除类型")
    public R<Void> deleteType(@PathVariable Long id) {
        SysDictType type = dictTypeMapper.selectById(id);
        if (type == null) {
            return R.ok();
        }
        dictTypeMapper.deleteById(id);
        dictDataMapper.delete(Wrappers.<SysDictData>lambdaQuery().eq(SysDictData::getDictType, type.getType()));
        return R.ok();
    }

    @GetMapping("/data")
    @PreAuthorize("hasAnyAuthority('system:dict:list','system:dict:add','system:dict:edit')")
    public R<List<SysDictData>> data(@RequestParam String dictType) {
        return R.ok(dictDataMapper.selectList(Wrappers.<SysDictData>lambdaQuery()
                .eq(SysDictData::getDictType, dictType)
                .orderByAsc(SysDictData::getSort)));
    }

    @PostMapping("/data")
    @PreAuthorize("hasAuthority('system:dict:add')")
    @OperLog(module = "字典管理", type = "新增数据")
    public R<Void> createData(@RequestBody SysDictData data) {
        if (!StringUtils.hasText(data.getDictType()) || !StringUtils.hasText(data.getLabel())) {
            throw new BizException("字典类型和标签不能为空");
        }
        data.setId(null);
        if (data.getSort() == null) {
            data.setSort(0);
        }
        if (data.getStatus() == null) {
            data.setStatus(1);
        }
        dictDataMapper.insert(data);
        return R.ok();
    }

    @PutMapping("/data")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", type = "修改数据")
    public R<Void> updateData(@RequestBody SysDictData data) {
        dictDataMapper.updateById(data);
        return R.ok();
    }

    @DeleteMapping("/data/{id}")
    @PreAuthorize("hasAuthority('system:dict:delete')")
    @OperLog(module = "字典管理", type = "删除数据")
    public R<Void> deleteData(@PathVariable Long id) {
        dictDataMapper.deleteById(id);
        return R.ok();
    }

    private void checkType(SysDictType type) {
        if (!StringUtils.hasText(type.getName()) || !StringUtils.hasText(type.getType())) {
            throw new BizException("字典名称和类型不能为空");
        }
        SysDictType same = dictTypeMapper.selectOne(Wrappers.<SysDictType>lambdaQuery()
                .eq(SysDictType::getType, type.getType()));
        if (same != null && !same.getId().equals(type.getId())) {
            throw new BizException("字典类型已存在");
        }
        if (type.getStatus() == null) {
            type.setStatus(1);
        }
    }
}