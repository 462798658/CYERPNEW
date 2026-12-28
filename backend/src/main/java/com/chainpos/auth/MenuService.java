package com.chainpos.auth;

import com.chainpos.common.Ctx;
import com.chainpos.common.SqlUtil;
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
        if (u == null) return List.of();
        List<Map<String, Object>> rows;
        if (u.isPlatformAdmin()) {
            rows = jdbc.queryForList("""
                    SELECT id,parent_id,menu_name,menu_type,permission_code,route_path,component,icon,sort,visible
                    FROM sys_menu WHERE status = 1 AND visible = 1 AND menu_type IN (1,2) AND client_type = 1
                    ORDER BY parent_id, sort, id
                    """);
        } else {
            rows = jdbc.queryForList("""
                    SELECT m.id,m.parent_id,m.menu_name,m.menu_type,m.permission_code,m.route_path,m.component,m.icon,m.sort,m.visible
                    FROM sys_menu m
                    WHERE m.status = 1 AND m.visible = 1 AND m.menu_type IN (1,2)
                      AND m.client_type = ? AND m.platform_only = 0
                      AND m.id IN (SELECT rm.menu_id FROM sys_role_menu rm
                                   JOIN sys_user_role ur ON ur.role_id = rm.role_id WHERE ur.user_id = ?)
                    ORDER BY m.parent_id, m.sort, m.id
                    """, u.getClientType(), u.getUserId());
        }
        Map<Long, Map<String, Object>> index = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            long id = SqlUtil.longOf(r.get("id"));
            node.put("id", id);
            node.put("parentId", SqlUtil.longOf(r.get("parent_id")));
            node.put("name", r.get("menu_name"));
            node.put("type", SqlUtil.intOf(r.get("menu_type"), 1));
            node.put("perm", SqlUtil.str(r.get("permission_code")));
            node.put("path", SqlUtil.str(r.get("route_path")));
            node.put("component", SqlUtil.str(r.get("component")));
            node.put("icon", SqlUtil.str(r.get("icon")));
            node.put("children", new ArrayList<Map<String, Object>>());
            index.put(id, node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : index.values()) {
            long pid = SqlUtil.longOf(node.get("parentId"));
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
