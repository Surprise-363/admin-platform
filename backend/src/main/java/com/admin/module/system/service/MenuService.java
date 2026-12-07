package com.admin.module.system.service;

import com.admin.module.system.entity.SysMenu;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.entity.SysRoleMenu;
import com.admin.module.system.entity.SysUserRole;
import com.admin.module.system.mapper.SysMenuMapper;
import com.admin.module.system.mapper.SysRoleMapper;
import com.admin.module.system.mapper.SysRoleMenuMapper;
import com.admin.module.system.mapper.SysUserRoleMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MenuService {

    private final SysMenuMapper menuMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    public List<Long> roleIdsOf(Long userId) {
        return userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId))
                .stream().map(SysUserRole::getRoleId).toList();
    }

    public boolean isSuperAdmin(Long userId) {
        List<Long> roleIds = roleIdsOf(userId);
        if (roleIds.isEmpty()) {
            return false;
        }
        return roleMapper.selectBatchIds(roleIds).stream().anyMatch(r -> "admin".equals(r.getCode()));
    }

    public List<Long> menuIdsOf(Long userId) {
        if (isSuperAdmin(userId)) {
            return menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery().eq(SysMenu::getStatus, 1))
                    .stream().map(SysMenu::getId).toList();
        }
        List<Long> roleIds = roleIdsOf(userId);
        if (roleIds.isEmpty()) {
            return List.of();
        }
        return roleMenuMapper.selectList(Wrappers.<SysRoleMenu>lambdaQuery().in(SysRoleMenu::getRoleId, roleIds))
                .stream().map(SysRoleMenu::getMenuId).distinct().toList();
    }

    public List<String> permsOf(Long userId) {
        List<Long> menuIds = menuIdsOf(userId);
        if (menuIds.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectBatchIds(menuIds).stream()
                .filter(m -> Objects.equals(m.getStatus(), 1) && StringUtils.hasText(m.getPerms()))
                .map(SysMenu::getPerms)
                .distinct()
                .toList();
    }

    public List<SysMenu> routeTreeOf(Long userId) {
        List<Long> menuIds = menuIdsOf(userId);
        if (menuIds.isEmpty()) {
            return List.of();
        }
        List<SysMenu> menus = menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery()
                .in(SysMenu::getId, menuIds)
                .in(SysMenu::getType, "M", "C")
                .eq(SysMenu::getStatus, 1)
                .eq(SysMenu::getVisible, 1)
                .orderByAsc(SysMenu::getSort));
        return buildTree(menus);
    }

    public List<SysMenu> allTree() {
        List<SysMenu> menus = menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery()
                .orderByAsc(SysMenu::getSort).orderByAsc(SysMenu::getId));
        return buildTree(menus);
    }

    public List<SysMenu> buildTree(List<SysMenu> flat) {
        Map<Long, SysMenu> idMap = flat.stream().collect(Collectors.toMap(SysMenu::getId, m -> m, (a, b) -> a, LinkedHashMap::new));
        Set<Long> idSet = idMap.keySet();
        List<SysMenu> roots = new ArrayList<>();
        for (SysMenu menu : flat) {
            if (menu.getParentId() == null || menu.getParentId() == 0 || !idSet.contains(menu.getParentId())) {
                roots.add(menu);
            } else {
                SysMenu parent = idMap.get(menu.getParentId());
                if (parent == null) {
                    roots.add(menu);
                } else {
                    if (parent.getChildren() == null) {
                        parent.setChildren(new ArrayList<>());
                    }
                    parent.getChildren().add(menu);
                }
            }
        }
        Comparator<SysMenu> cmp = Comparator
                .comparing((SysMenu m) -> m.getSort() == null ? 0 : m.getSort())
                .thenComparing(SysMenu::getId);
        sortRecursive(roots, cmp);
        return roots;
    }

    private void sortRecursive(List<SysMenu> nodes, Comparator<SysMenu> cmp) {
        nodes.sort(cmp);
        for (SysMenu node : nodes) {
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                sortRecursive(node.getChildren(), cmp);
            }
        }
    }

    public Set<Long> childMenuIds(Long menuId) {
        Set<Long> result = new HashSet<>();
        List<SysMenu> children = menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery().eq(SysMenu::getParentId, menuId));
        for (SysMenu child : children) {
            result.add(child.getId());
            result.addAll(childMenuIds(child.getId()));
        }
        return result;
    }
}