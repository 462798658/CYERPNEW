package com.chainpos.auth;

import com.chainpos.common.Ctx;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MenuService {
    private final JdbcTemplate jdbc;

    public MenuService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> tree() {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) {
            return List.of();
        }
        int clientType = u.getClientType();
        List<Map<String, Object>> rows;
        if (u.isPlatformAdmin()) {
            rows = jdbc.queryForList("""
                    SELECT id, parent_id, menu_name, menu_type, permission_code, route_path, component, icon, sort
                    FROM sys_menu
                    WHERE status = 1 AND visible = 1 AND menu_type IN (1,2) AND client_type = 1
                    ORDER BY parent_id, sort, id
                    """);
        } else {
            rows = jdbc.queryForList("""
                    SELECT m.id, m.parent_id, m.menu_name, m.menu_type,
                           m.permission_code, m.route_path, m.component, m.icon, m.sort
                    FROM sys_menu m
                    WHERE m.status = 1 AND m.visible = 1 AND m.menu_type IN (1,2)
                      AND m.client_type = ? AND m.platform_only = 0
                      AND m.id IN (SELECT rm.menu_id FROM sys_role_menu rm
                                   JOIN sys_user_role ur ON ur.role_id = rm.role_id
                                   WHERE ur.user_id = ?)
                    ORDER BY m.parent_id, m.sort, m.id
                    """, clientType, u.getUserId());
        }
        Map<Long, Map<String, Object>> index = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", ((Number) r.get("id")).longValue());
            node.put("parentId", ((Number) r.get("parent_id")).longValue());
            node.put("name", r.get("menu_name"));
            node.put("type", r.get("menu_type"));
            node.put("perm", r.get("permission_code") == null ? "" : r.get("permission_code"));
            node.put("path", r.get("route_path") == null ? "" : r.get("route_path"));
            node.put("component", r.get("component") == null ? "" : r.get("component"));
            node.put("icon", r.get("icon") == null ? "" : r.get("icon"));
            node.put("sort", r.get("sort"));
            node.put("children", new ArrayList<Map<String, Object>>());
            index.put(((Number) r.get("id")).longValue(), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : index.values()) {
            long pid = ((Number) node.get("parentId")).longValue();
            Map<String, Object> parent = index.get(pid);
            if (parent != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }
}
