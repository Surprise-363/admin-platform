package com.admin.module.system.controller;

import com.admin.common.BizException;
import com.admin.common.OperLog;
import com.admin.common.R;
import com.admin.module.system.entity.SysMenu;
import com.admin.module.system.entity.SysRoleMenu;
import com.admin.module.system.mapper.SysMenuMapper;
import com.admin.module.system.mapper.SysRoleMenuMapper;
import com.admin.module.system.service.MenuService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/system/menus")
@RequiredArgsConstructor
public class MenuController {

    private final MenuService menuService;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    @GetMapping("/tree")
    @PreAuthorize("hasAnyAuthority('system:menu:list','system:role:list','system:role:assign','system:role:edit')")
    public R<List<SysMenu>> tree() {
        return R.ok(menuService.allTree());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:menu:list')")
    public R<SysMenu> detail(@PathVariable Long id) {
        SysMenu menu = menuMapper.selectById(id);
        if (menu == null) {
            throw new BizException("菜单不存在");
        }
        return R.ok(menu);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:menu:add')")
    @OperLog(module = "菜单管理", type = "新增")
    public R<Void> create(@RequestBody SysMenu menu) {
        normalize(menu);
        menuMapper.insert(menu);
        return R.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('system:menu:edit')")
    @OperLog(module = "菜单管理", type = "修改")
    public R<Void> update(@RequestBody SysMenu menu) {
        normalize(menu);
        menuMapper.updateById(menu);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:menu:delete')")
    @OperLog(module = "菜单管理", type = "删除")
    public R<Void> delete(@PathVariable Long id) {
        Set<Long> children = menuService.childMenuIds(id);
        if (!children.isEmpty()) {
            throw new BizException("请先删除子菜单");
        }
        menuMapper.deleteById(id);
        roleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getMenuId, id));
        return R.ok();
    }

    private void normalize(SysMenu menu) {
        if (!StringUtils.hasText(menu.getName()) || !StringUtils.hasText(menu.getType())) {
            throw new BizException("菜单名称和类型不能为空");
        }
        if (menu.getParentId() == null) {
            menu.setParentId(0L);
        }
        if (menu.getSort() == null) {
            menu.setSort(0);
        }
        if (menu.getVisible() == null) {
            menu.setVisible(1);
        }
        if (menu.getStatus() == null) {
            menu.setStatus(1);
        }
    }
}