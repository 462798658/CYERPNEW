package com.chainpos.security;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RBAC 权限：由角色-菜单关系计算权限码集合，5 分钟本地缓存；
 * 角色/授权变更时主动失效。
 */
@Service
public class PermissionService {
    private final JdbcTemplate jdbc;
    private final Map<Long, Cache> cache = new ConcurrentHashMap<>();

    public PermissionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cache(Set<String> perms, long expireAt) {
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
        cache.put(userId, new Cache(set, System.currentTimeMillis() + 5 * 60 * 1000));
        return set;
    }

    public boolean has(String code) {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) {
            return false;
        }
        if (u.isPlatformAdmin()) {
            return true;
        }
        return perms(u.getUserId()).contains(code);
    }

    public void require(String code) {
        if (!has(code)) {
            throw new BizException(403, "无权限：" + code);
        }
    }

    public void invalidate(Long userId) {
        if (userId == null) {
            cache.clear();
        } else {
            cache.remove(userId);
        }
    }

    public void invalidateAll() {
        cache.clear();
    }
}
