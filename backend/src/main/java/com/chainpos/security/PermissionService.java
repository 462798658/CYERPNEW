package com.chainpos.security;

import com.chainpos.common.Ctx;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PermissionService {
    private final JdbcTemplate jdbc;
    private final Map<Long, Cache> cache = new ConcurrentHashMap<>();

    private record Cache(Set<String> perms, long expireAt) {}

    public PermissionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Set<String> perms(Long userId) {
        Cache c = cache.get(userId);
        if (c != null && c.expireAt > System.currentTimeMillis()) {
            return c.perms;
        }
        List<String> codes = jdbc.queryForList("""
                SELECT DISTINCT m.permission_code FROM sys_user_role ur
                JOIN sys_role_menu rm ON rm.role_id = ur.role_id
                JOIN sys_menu m ON m.id = rm.menu_id
                WHERE ur.user_id = ? AND m.permission_code <> '' AND m.status = 1
                """, String.class, userId);
        Set<String> set = new HashSet<>(codes);
        cache.put(userId, new Cache(set, System.currentTimeMillis() + 5 * 60_000L));
        return set;
    }

    public boolean has(String code) {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) return false;
        if (u.isPlatformAdmin()) return true;
        return perms(u.getUserId()).contains(code);
    }

    public void invalidateAll() {
        cache.clear();
    }

    public void invalidate(Long userId) {
        if (userId == null) cache.clear();
        else cache.remove(userId);
    }
}
