package com.admin.module.system.controller;

import com.admin.common.IpUtils;
import com.admin.common.R;
import com.admin.module.system.entity.SysMenu;
import com.admin.module.system.service.AuthService;
import com.admin.module.system.service.MenuService;
import com.admin.security.CaptchaService;
import com.admin.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final MenuService menuService;
    private final CaptchaService captchaService;

    @GetMapping("/captcha")
    public R<Map<String, String>> captcha() {
        return R.ok(captchaService.generate());
    }

    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody AuthService.LoginReq req, HttpServletRequest request) {
        return R.ok(authService.login(req, IpUtils.getIp(request), request.getHeader("User-Agent")));
    }

    @PostMapping("/refresh")
    public R<Map<String, Object>> refresh(@RequestBody Map<String, String> body) {
        return R.ok(authService.refresh(body.get("refreshToken")));
    }

    @GetMapping("/me")
    public R<Map<String, Object>> me() {
        return R.ok(authService.me());
    }

    @GetMapping("/menus")
    public R<List<SysMenu>> menus() {
        return R.ok(menuService.routeTreeOf(SecurityUtils.userId()));
    }

    @PostMapping("/logout")
    public R<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return R.ok();
    }

    @PutMapping("/password")
    public R<Void> changePassword(@RequestBody Map<String, String> body) {
        authService.changePassword(body.get("oldPassword"), body.get("newPassword"));
        return R.ok();
    }
}