package com.admin.module.system.service;

import com.admin.common.BizException;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.entity.SysRoleMenu;
import com.admin.module.system.entity.SysUserRole;
import com.admin.module.system.mapper.SysRoleMapper;
import com.admin.module.system.mapper.SysRoleMenuMapper;
import com.admin.module.system.mapper.SysUserRoleMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RoleService {

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;

    public Page<SysRole> page(String keyword, long page, long size) {
        LambdaQueryWrapper<SysRole> qw = Wrappers.<SysRole>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysRole::getName, keyword).or().like(SysRole::getCode, keyword));
        }
        qw.orderByAsc(SysRole::getSort).orderByAsc(SysRole::getId);
        return roleMapper.selectPage(new Page<>(page, size), qw);
    }

    public List<SysRole> listAll() {
        return roleMapper.selectList(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getStatus, 1).orderByAsc(SysRole::getSort));
    }

    public SysRole detail(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException("角色不存在");
        }
        List<Long> menuIds = roleMenuMapper.selectList(Wrappers.<SysRoleMenu>lambdaQuery()
                        .eq(SysRoleMenu::getRoleId, id))
                .stream().map(SysRoleMenu::getMenuId).toList();
        role.setMenuIds(menuIds);
        return role;
    }

    @Transactional
    public void save(SysRole role) {
        if (!StringUtils.hasText(role.getName()) || !StringUtils.hasText(role.getCode())) {
            throw new BizException("角色名称和编码不能为空");
        }
        SysRole sameCode = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getCode, role.getCode()));
        if (sameCode != null && !sameCode.getId().equals(role.getId())) {
            throw new BizException("角色编码已存在");
        }
        if (role.getId() == null) {
            roleMapper.insert(role);
        } else {
            SysRole existing = roleMapper.selectById(role.getId());
            if (existing == null) {
                throw new BizException("角色不存在");
            }
            if ("admin".equals(existing.getCode()) && !"admin".equals(role.getCode())) {
                throw new BizException("内置管理员角色编码不可修改");
            }
            roleMapper.updateById(role);
        }
        roleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getRoleId, role.getId()));
        if (role.getMenuIds() != null) {
            for (Long menuId : role.getMenuIds()) {
                SysRoleMenu relation = new SysRoleMenu();
                relation.setRoleId(role.getId());
                relation.setMenuId(menuId);
                roleMenuMapper.insert(relation);
            }
        }
    }

    @Transactional
    public void delete(List<Long> ids) {
        for (Long id : ids) {
            SysRole role = roleMapper.selectById(id);
            if (role == null) {
                continue;
            }
            if ("admin".equals(role.getCode())) {
                throw new BizException("内置管理员角色不可删除");
            }
            Long bound = userRoleMapper.selectCount(Wrappers.<SysUserRole>lambdaQuery()
                    .eq(SysUserRole::getRoleId, id));
            if (bound != null && bound > 0) {
                throw new BizException("角色「" + role.getName() + "」已分配给用户，不能删除");
            }
        }
        roleMapper.deleteBatchIds(ids);
        roleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().in(SysRoleMenu::getRoleId, ids));
    }
}