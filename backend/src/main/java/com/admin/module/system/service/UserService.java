package com.admin.module.system.service;

import com.admin.common.BizException;
import com.admin.common.PageResult;
import com.admin.module.system.entity.SysConfig;
import com.admin.module.system.entity.SysDept;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.entity.SysUserRole;
import com.admin.module.system.mapper.SysConfigMapper;
import com.admin.module.system.mapper.SysDeptMapper;
import com.admin.module.system.mapper.SysRoleMapper;
import com.admin.module.system.mapper.SysUserMapper;
import com.admin.module.system.mapper.SysUserRoleMapper;
import com.admin.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysDeptMapper deptMapper;
    private final SysConfigMapper configMapper;
    private final DeptService deptService;
    private final MenuService menuService;
    private final PasswordEncoder passwordEncoder;

    public PageResult<SysUser> page(String keyword, Long deptId, Integer status, long page, long size) {
        Long currentId = SecurityUtils.userId();
        int scope = effectiveScope(currentId);
        LambdaQueryWrapper<SysUser> qw = Wrappers.<SysUser>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getNickname, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        if (deptId != null) {
            qw.eq(SysUser::getDeptId, deptId);
        }
        if (status != null) {
            qw.eq(SysUser::getStatus, status);
        }
        applyScope(qw, currentId, scope);
        qw.orderByAsc(SysUser::getId);
        Page<SysUser> result = userMapper.selectPage(new Page<>(page, size), qw);
        fillDisplay(result.getRecords());
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    private void applyScope(LambdaQueryWrapper<SysUser> qw, Long currentId, int scope) {
        if (scope == 1) {
            return;
        }
        SysUser current = userMapper.selectById(currentId);
        if (scope == 4 || current == null || current.getDeptId() == null) {
            qw.eq(SysUser::getId, currentId);
        } else if (scope == 2) {
            qw.eq(SysUser::getDeptId, current.getDeptId());
        } else {
            Set<Long> deptIds = deptService.subtreeIds(current.getDeptId());
            qw.in(SysUser::getDeptId, deptIds);
        }
    }

    public List<SysUser> listForExport(Long operatorId) {
        LambdaQueryWrapper<SysUser> qw = Wrappers.<SysUser>lambdaQuery();
        applyScope(qw, operatorId, effectiveScope(operatorId));
        qw.orderByAsc(SysUser::getId);
        List<SysUser> users = userMapper.selectList(qw);
        fillDisplay(users);
        return users;
    }

    public int effectiveScope(Long userId) {
        List<Long> roleIds = menuService.roleIdsOf(userId);
        if (roleIds.isEmpty()) {
            return 4;
        }
        return roleMapper.selectBatchIds(roleIds).stream()
                .map(SysRole::getDataScope)
                .filter(Objects::nonNull)
                .min(Integer::compareTo)
                .orElse(4);
    }

    private void fillDisplay(List<SysUser> users) {
        if (users.isEmpty()) {
            return;
        }
        Map<Long, String> deptNames = deptMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysDept::getId, SysDept::getName, (a, b) -> a));
        List<Long> userIds = users.stream().map(SysUser::getId).toList();
        List<SysUserRole> relations = userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                .in(SysUserRole::getUserId, userIds));
        Map<Long, SysRole> roles = roleMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysRole::getId, Function.identity(), (a, b) -> a));
        Map<Long, List<Long>> userRoleIds = relations.stream()
                .collect(Collectors.groupingBy(SysUserRole::getUserId,
                        Collectors.mapping(SysUserRole::getRoleId, Collectors.toList())));
        for (SysUser user : users) {
            user.setDeptName(deptNames.get(user.getDeptId()));
            List<Long> rids = userRoleIds.getOrDefault(user.getId(), List.of());
            user.setRoleIds(rids);
            user.setRoleNames(rids.stream().map(roles::get).filter(Objects::nonNull)
                    .map(SysRole::getName).collect(Collectors.joining(", ")));
        }
    }

    public SysUser findByUsername(String username) {
        return userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
    }

    public SysUser detail(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        List<Long> roleIds = userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getUserId, id))
                .stream().map(SysUserRole::getRoleId).toList();
        user.setRoleIds(roleIds);
        user.setDeptName(deptService.nameOf(user.getDeptId()));
        return user;
    }

    @Transactional
    public Long create(SysUser user) {
        if (!StringUtils.hasText(user.getUsername())) {
            throw new BizException("用户名不能为空");
        }
        if (findByUsername(user.getUsername()) != null) {
            throw new BizException("用户名已存在");
        }
        if (!StringUtils.hasText(user.getNickname())) {
            user.setNickname(user.getUsername());
        }
        String rawPassword = StringUtils.hasText(user.getPassword()) ? user.getPassword() : initPassword();
        user.setPassword(passwordEncoder.encode(rawPassword));
        if (user.getStatus() == null) {
            user.setStatus(1);
        }
        if (user.getSex() == null) {
            user.setSex(2);
        }
        userMapper.insert(user);
        saveRoles(user.getId(), user.getRoleIds());
        return user.getId();
    }

    @Transactional
    public void update(SysUser user) {
        SysUser existing = userMapper.selectById(user.getId());
        if (existing == null) {
            throw new BizException("用户不存在");
        }
        if (StringUtils.hasText(user.getUsername()) && !user.getUsername().equals(existing.getUsername())) {
            if (findByUsername(user.getUsername()) != null) {
                throw new BizException("用户名已存在");
            }
        }
        user.setPassword(null);
        userMapper.updateById(user);
        saveRoles(user.getId(), user.getRoleIds());
    }

    @Transactional
    public void delete(List<Long> ids) {
        Long current = SecurityUtils.userId();
        if (ids.contains(1L)) {
            throw new BizException("内置管理员不可删除");
        }
        if (ids.contains(current)) {
            throw new BizException("不能删除当前登录用户");
        }
        userMapper.deleteBatchIds(ids);
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().in(SysUserRole::getUserId, ids));
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        if (!StringUtils.hasText(password) || password.length() < 6) {
            throw new BizException("密码长度不能少于 6 位");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setPassword(passwordEncoder.encode(password));
        userMapper.updateById(user);
    }

    public void updateStatus(Long id, Integer status) {
        if (id == 1L && status == 0) {
            throw new BizException("内置管理员不可停用");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(status);
        userMapper.updateById(user);
    }

    private void saveRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId));
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        for (Long roleId : roleIds) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userId);
            relation.setRoleId(roleId);
            userRoleMapper.insert(relation);
        }
    }

    private String initPassword() {
        SysConfig config = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, "sys.user.initPassword"));
        return config == null || !StringUtils.hasText(config.getConfigValue()) ? "admin123" : config.getConfigValue();
    }

    public List<Map<String, Object>> options(String keyword) {
        LambdaQueryWrapper<SysUser> qw = Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getStatus, 1);
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysUser::getNickname, keyword).or().like(SysUser::getUsername, keyword));
        }
        qw.orderByAsc(SysUser::getId).last("limit 50");
        List<SysUser> users = userMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysUser user : users) {
            result.add(Map.of("id", user.getId(), "username", user.getUsername(), "nickname", user.getNickname()));
        }
        return result;
    }

    public boolean isAdmin(Long userId) {
        return menuService.isSuperAdmin(userId);
    }

    public List<Long> roleIdsOf(Long userId) {
        return menuService.roleIdsOf(userId);
    }
}