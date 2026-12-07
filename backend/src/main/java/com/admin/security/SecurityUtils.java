package com.admin.security;

import com.admin.common.BizException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {
    private SecurityUtils() {
    }

    public static LoginUser current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginUser user)) {
            throw new BizException(401, "登录状态失效，请重新登录");
        }
        return user;
    }

    public static Long userId() {
        return current().id();
    }

    public static String username() {
        return current().username();
    }
}