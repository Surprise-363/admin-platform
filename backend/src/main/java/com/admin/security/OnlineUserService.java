package com.admin.security;

import lombok.Data;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OnlineUserService {

    @Data
    public static class OnlineUser {
        private Long userId;
        private String username;
        private String nickname;
        private String token;
        private String ip;
        private LocalDateTime loginTime;
        private LocalDateTime lastAccess;
    }

    private final Map<Long, OnlineUser> online = new ConcurrentHashMap<>();
    private final Map<String, Long> blacklist = new ConcurrentHashMap<>();

    public void login(Long userId, String username, String nickname, String token, String ip) {
        OnlineUser u = new OnlineUser();
        u.setUserId(userId);
        u.setUsername(username);
        u.setNickname(nickname);
        u.setToken(token);
        u.setIp(ip);
        u.setLoginTime(LocalDateTime.now());
        u.setLastAccess(LocalDateTime.now());
        online.put(userId, u);
    }

    public void touch(Long userId) {
        OnlineUser u = online.get(userId);
        if (u != null) {
            u.setLastAccess(LocalDateTime.now());
        }
    }

    public void logout(String token) {
        online.values().removeIf(u -> u.getToken().equals(token));
        blacklist.put(token, System.currentTimeMillis() + 12 * 3600_000L);
    }

    public void kick(Long userId) {
        OnlineUser u = online.remove(userId);
        if (u != null) {
            blacklist.put(u.getToken(), System.currentTimeMillis() + 12 * 3600_000L);
        }
    }

    public boolean isBlacklisted(String token) {
        Long expireAt = blacklist.get(token);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            blacklist.remove(token);
            return false;
        }
        return true;
    }

    public List<OnlineUser> list() {
        return online.values().stream()
                .sorted(Comparator.comparing(OnlineUser::getLastAccess).reversed())
                .toList();
    }

    public boolean isOnline(Long userId) {
        return online.containsKey(userId);
    }
}