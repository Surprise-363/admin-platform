package com.admin.module.system.service;

import com.admin.common.BizException;
import com.admin.module.system.entity.SysLoginLog;
import com.admin.module.system.entity.SysRole;
import com.admin.module.system.entity.SysUser;
import com.admin.module.system.mapper.SysLoginLogMapper;
import com.admin.module.system.mapper.SysRoleMapper;
import com.admin.module.system.mapper.SysUserMapper;
import com.admin.security.CaptchaService;
import com.admin.security.JwtUtil;
import com.admin.security.LoginUser;
import com.admin.security.OnlineUserService;
import com.admin.security.SecurityUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import io.jsonwebtoken.Claims;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final MenuService menuService;
    private final CaptchaService captchaService;
    private final JwtUtil jwtUtil;
    private final OnlineUserService onlineUserService;
    private final PasswordEncoder passwordEncoder;

    @Data
    public static class LoginReq {
        private String username;
        private String password;
        private String uuid;
        private String captcha;
    }

    public Map<String, Object> login(LoginReq req, String ip, String userAgent) {
        if (!StringUtils.hasText(req.getUsername()) || !StringUtils.hasText(req.getPassword())) {
            throw new BizException("请输入用户名和密码");
        }
        if (!captchaService.verify(req.getUuid(), req.getCaptcha())) {
            recordLogin(req.getUsername(), ip, userAgent, 0, "验证码错误");
            throw new BizException("验证码错误或已过期");
        }
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, req.getUsername()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            recordLogin(req.getUsername(), ip, userAgent, 0, "用户名或密码错误");
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            recordLogin(req.getUsername(), ip, userAgent, 0, "账号已停用");
            throw new BizException("账号已停用，请联系管理员");
        }
        List<String> perms = menuService.permsOf(user.getId());
        String accessToken = jwtUtil.createAccessToken(user.getId(), user.getUsername(), user.getNickname(), perms);
        String refreshToken = jwtUtil.createRefreshToken(user.getId(), user.getUsername());
        onlineUserService.login(user.getId(), user.getUsername(), user.getNickname(), accessToken, ip);
        SysUser touch = new SysUser();
        touch.setId(user.getId());
        touch.setLastLoginTime(LocalDateTime.now());
        userMapper.updateById(touch);
        recordLogin(user.getUsername(), ip, userAgent, 1, "登录成功");

        Map<String, Object> data = new HashMap<>();
        data.put("accessToken", accessToken);
        data.put("refreshToken", refreshToken);
        return data;
    }

    public Map<String, Object> refresh(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new BizException(401, "刷新令牌不能为空");
        }
        Claims claims;
        try {
            claims = jwtUtil.parse(refreshToken);
        } catch (Exception e) {
            throw new BizException(401, "登录已过期，请重新登录");
        }
        if (!JwtUtil.TYPE_REFRESH.equals(claims.get("type", String.class))) {
            throw new BizException(401, "无效的刷新令牌");
        }
        Long userId = Long.valueOf(claims.getSubject());
        SysUser user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(401, "账号不可用，请重新登录");
        }
        List<String> perms = menuService.permsOf(userId);
        String accessToken = jwtUtil.createAccessToken(user.getId(), user.getUsername(), user.getNickname(), perms);
        onlineUserService.login(user.getId(), user.getUsername(), user.getNickname(), accessToken,
                onlineUserService.list().stream().filter(u -> u.getUserId().equals(userId))
                        .map(OnlineUserService.OnlineUser::getIp).findFirst().orElse(""));
        return Map.of("accessToken", accessToken);
    }

    public Map<String, Object> me() {
        Long userId = SecurityUtils.userId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        List<Long> roleIds = menuService.roleIdsOf(userId);
        List<Map<String, Object>> roles = roleIds.isEmpty() ? List.of()
                : roleMapper.selectBatchIds(roleIds).stream()
                .map(r -> Map.<String, Object>of("id", r.getId(), "name", r.getName(), "code", r.getCode()))
                .toList();
        Map<String, Object> data = new HashMap<>();
        data.put("user", Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "nickname", user.getNickname(),
                "deptId", user.getDeptId() == null ? 0 : user.getDeptId(),
                "avatar", ""));
        data.put("roles", roles);
        data.put("perms", menuService.permsOf(userId));
        return data;
    }

    public void logout(String authorization) {
        if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")) {
            onlineUserService.logout(authorization.substring(7));
        }
    }

    public void changePassword(String oldPassword, String newPassword) {
        if (!StringUtils.hasText(newPassword) || newPassword.length() < 6) {
            throw new BizException("新密码长度不能少于 6 位");
        }
        LoginUser current = SecurityUtils.current();
        SysUser user = userMapper.selectById(current.id());
        if (user == null || !passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BizException("原密码不正确");
        }
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(update);
    }

    private void recordLogin(String username, String ip, String userAgent, int status, String msg) {
        SysLoginLog log = new SysLoginLog();
        log.setUsername(username);
        log.setIp(ip);
        log.setBrowser(parseBrowser(userAgent));
        log.setOs(parseOs(userAgent));
        log.setStatus(status);
        log.setMsg(msg);
        loginLogMapper.insert(log);
    }

    private String parseBrowser(String ua) {
        if (ua == null) {
            return "未知";
        }
        if (ua.contains("Edg/")) {
            return "Edge";
        }
        if (ua.contains("Chrome/")) {
            return "Chrome";
        }
        if (ua.contains("Firefox/")) {
            return "Firefox";
        }
        if (ua.contains("Safari/")) {
            return "Safari";
        }
        return "其他";
    }

    private String parseOs(String ua) {
        if (ua == null) {
            return "未知";
        }
        if (ua.contains("Windows")) {
            return "Windows";
        }
        if (ua.contains("Mac OS")) {
            return "macOS";
        }
        if (ua.contains("Android")) {
            return "Android";
        }
        if (ua.contains("iPhone") || ua.contains("iPad")) {
            return "iOS";
        }
        if (ua.contains("Linux")) {
            return "Linux";
        }
        return "其他";
    }

    public SysUser currentUser() {
        SysUser user = userMapper.selectById(SecurityUtils.userId());
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        return user;
    }

    public SysRole roleOfCode(String code) {
        return roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getCode, code));
    }
}