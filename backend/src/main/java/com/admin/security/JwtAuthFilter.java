package com.admin.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final OnlineUserService onlineUserService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                if (!onlineUserService.isBlacklisted(token)) {
                    Claims claims = jwtUtil.parse(token);
                    if (JwtUtil.TYPE_ACCESS.equals(claims.get("type", String.class))) {
                        Long userId = Long.valueOf(claims.getSubject());
                        String username = claims.get("username", String.class);
                        String nickname = claims.get("nickname", String.class);
                        String perms = claims.get("perms", String.class);
                        List<SimpleGrantedAuthority> authorities = StringUtils.hasText(perms)
                                ? Arrays.stream(perms.split(" "))
                                .filter(StringUtils::hasText)
                                .map(SimpleGrantedAuthority::new)
                                .toList()
                                : List.of();
                        LoginUser loginUser = new LoginUser(userId, username, nickname, perms);
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        onlineUserService.touch(userId);
                    }
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}