package com.chainpos.system;

import com.chainpos.auth.AuthService;
import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.PermissionService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class SystemService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final PermissionService permissions;

    public SystemService(JdbcTemplate jdbc, IdGen idGen, PermissionService permissions) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.permissions = permissions;
    }

    public Map<String, Object> users(String keyword, Long storeId, int pageNum, int pageSize) {
        StringBuilder sql = new StringBuilder("""
                SELECT u.id,u.employee_no,u.username,u.real_name,u.phone,u.position,u.status,u.store_id,
                       u.is_platform_admin,u.last_login_at,u.created_at
                FROM sys_user u WHERE u.deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>();
        if (!Ctx.isPlatform()) {
            sql.append(" AND u.tenant_id = ?");
            args.add(Ctx.tenantId());
        }
        if (Ctx.user() != null && Ctx.user().isStoreScoped()) {
            List<Long> ids = Ctx.user().getStoreIds();
            if (ids.isEmpty()) return Map.of("total", 0, "records", List.of());
            sql.append(" AND u.store_id IN (").append(String.join(",", Collections.nCopies(ids.size(), "?"))).append(")");
            args.addAll(ids);
        } else if (storeId != null && storeId > 0) {
            sql.append(" AND u.store_id = ?");
            args.add(storeId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE ? OR u.real_name LIKE ? OR u.employee_no LIKE ?)");
            for (int i = 0; i < 3; i++) args.add("%" + keyword.trim() + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM (" + sql + ") t", Long.class, args.toArray());
        sql.append(" ORDER BY u.id DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("employeeNo", r.get("employee_no"));
            m.put("username", r.get("username"));
            m.put("realName", r.get("real_name"));
            m.put("phone", r.get("phone"));
            m.put("position", r.get("position"));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("storeId", SqlUtil.longOf(r.get("store_id")));
            m.put("isPlatformAdmin", SqlUtil.intOf(r.get("is_platform_admin"), 0));
            m.put("lastLoginAt", SqlUtil.normalize(r.get("last_login_at")));
            m.put("createdAt", SqlUtil.normalize(r.get("created_at")));
            m.put("storeName", jdbc.query("SELECT store_name FROM sys_store WHERE id = ?",
                    rs -> rs.next() ? rs.getString(1) : "", r.get("store_id")));
            m.put("roleNames", jdbc.queryForList("""
                    SELECT r.role_name FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id
                    WHERE ur.user_id = ? ORDER BY r.id
                    """, String.class, r.get("id")));
            m.put("roleIds", jdbc.queryForList("SELECT role_id FROM sys_user_role WHERE user_id = ?",
                    Long.class, r.get("id")));
            out.add(m);
        }
        return Map.of("total", total, "records", out);
    }

    @Transactional
    public Map<String, Object> saveUser(Map<String, Object> body) {
        Long id = SqlUtil.longOf(body.get("id"));
        String username = SqlUtil.str(body.get("username"));
        String realName = SqlUtil.str(body.get("realName"));
        if (username.isBlank() || realName.isBlank()) throw new BizException("账号与姓名不能为空");
        boolean create = id == 0;
        long tenantId = Ctx.tenantId();
        long storeId = SqlUtil.longOf(body.get("storeId"));
        if (Ctx.user() != null && Ctx.user().isStoreScoped()) storeId = Ctx.currentStoreId();
        if (create) {
            Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE username = ? AND deleted_flag = 0",
                    Long.class, username);
            if (exists != null && exists > 0) throw new BizException("登录账号已存在");
            id = idGen.next();
            jdbc.update("""
                    INSERT INTO sys_user (id,tenant_id,store_id,employee_no,username,password_hash,real_name,phone,position,
                        status,remark,deleted_flag,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,0,CURRENT_TIMESTAMP)
                    """, id, tenantId, storeId,
                    SqlUtil.str(body.get("employeeNo")).isBlank() ? "E" + id : SqlUtil.str(body.get("employeeNo")),
                    username, AuthService.ENCODER.encode(SqlUtil.str(body.get("password")).isBlank() ? "123456" : SqlUtil.str(body.get("password"))),
                    realName, SqlUtil.str(body.get("phone")), SqlUtil.str(body.get("position")),
                    SqlUtil.intOf(body.get("status"), 1), SqlUtil.str(body.get("remark")));
        } else {
            jdbc.update("""
                    UPDATE sys_user SET real_name=?,store_id=?,phone=?,position=?,status=?,remark=?,updated_at=CURRENT_TIMESTAMP
                    WHERE id=?
                    """, realName, storeId, SqlUtil.str(body.get("phone")), SqlUtil.str(body.get("position")),
                    SqlUtil.intOf(body.get("status"), 1), SqlUtil.str(body.get("remark")), id);
        }
        if (body.get("roleIds") instanceof List<?> roleIds) {
            jdbc.update("DELETE FROM sys_user_role WHERE user_id = ?", id);
            for (Object rid : roleIds) {
                jdbc.update("INSERT INTO sys_user_role (id,tenant_id,user_id,role_id,scope_type,scope_id,created_at) VALUES (?,?,?,?,1,0,CURRENT_TIMESTAMP)",
                        idGen.next(), tenantId, id, SqlUtil.longOf(rid));
            }
        }
        if (storeId > 0) {
            Long count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user_store WHERE user_id = ? AND store_id = ?",
                    Long.class, id, storeId);
            if (count == null || count == 0) {
                jdbc.update("INSERT INTO sys_user_store (id,tenant_id,user_id,store_id,is_default,created_at) VALUES (?,?,?,?,1,CURRENT_TIMESTAMP)",
                        idGen.next(), tenantId, id, storeId);
            }
        }
        permissions.invalidate(id);
        return Map.of("id", id);
    }

    public void deleteUser(Long id) {
        Map<String, Object> user = jdbc.queryForMap("SELECT is_platform_admin FROM sys_user WHERE id = ?", id);
        if (SqlUtil.intOf(user.get("is_platform_admin"), 0) == 1) throw new BizException("平台管理员不可删除");
        jdbc.update("UPDATE sys_user SET deleted_flag = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        permissions.invalidate(id);
    }

    public void resetPassword(Long id) {
        int n = jdbc.update("UPDATE sys_user SET password_hash = ? WHERE id = ?",
                AuthService.ENCODER.encode("123456"), id);
        if (n == 0) throw new BizException("用户不存在");
    }

    public List<Map<String, Object>> roles() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT r.id,r.role_code,r.role_name,r.role_type,r.data_scope,r.is_system,r.status,r.remark,r.created_at,
                       (SELECT COUNT(*) FROM sys_user_role ur WHERE ur.role_id = r.id) AS user_count,
                       (SELECT COUNT(*) FROM sys_role_menu rm WHERE rm.role_id = r.id) AS menu_count
                FROM sys_role r WHERE r.tenant_id = ? AND r.deleted_flag = 0 ORDER BY r.role_type, r.id
                """, Ctx.tenantId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("roleCode", r.get("role_code"));
            m.put("roleName", r.get("role_name"));
            m.put("roleType", SqlUtil.intOf(r.get("role_type"), 3));
            m.put("dataScope", SqlUtil.intOf(r.get("data_scope"), 5));
            m.put("isSystem", SqlUtil.intOf(r.get("is_system"), 0));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("remark", r.get("remark"));
            m.put("createdAt", SqlUtil.normalize(r.get("created_at")));
            m.put("userCount", SqlUtil.longOf(r.get("user_count")));
            m.put("menuCount", SqlUtil.longOf(r.get("menu_count")));
            out.add(m);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> saveRole(Map<String, Object> body) {
        long id = SqlUtil.longOf(body.get("id"));
        String name = SqlUtil.str(body.get("roleName"));
        if (name.isBlank()) throw new BizException("角色名称不能为空");
        String code = SqlUtil.str(body.get("roleCode"));
        if (code.isBlank()) code = "ROLE_" + System.currentTimeMillis();
        int type = SqlUtil.intOf(body.get("roleType"), 3);
        int scope = SqlUtil.intOf(body.get("dataScope"), 5);
        if (id == 0) {
            id = idGen.next();
            jdbc.update("""
                    INSERT INTO sys_role (id,tenant_id,role_code,role_name,role_type,data_scope,is_system,status,remark,deleted_flag,created_at)
                    VALUES (?,?,?,?,?,?,0,1,?,0,CURRENT_TIMESTAMP)
                    """, id, Ctx.tenantId(), code, name, type, scope, SqlUtil.str(body.get("remark")));
        } else {
            jdbc.update("""
                    UPDATE sys_role SET role_code=?,role_name=?,role_type=?,data_scope=?,remark=?,updated_at=CURRENT_TIMESTAMP
                    WHERE id=? AND tenant_id=?
                    """, code, name, type, scope, SqlUtil.str(body.get("remark")), id, Ctx.tenantId());
        }
        if (body.get("menuIds") instanceof List<?> menuIds) {
            jdbc.update("DELETE FROM sys_role_menu WHERE role_id = ?", id);
            for (Object mid : menuIds) {
                jdbc.update("INSERT INTO sys_role_menu (id,tenant_id,role_id,menu_id,created_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",
                        idGen.next(), Ctx.tenantId(), id, SqlUtil.longOf(mid));
            }
            permissions.invalidateAll();
        }
        return Map.of("id", id);
    }

    public void deleteRole(Long id) {
        Map<String, Object> role = jdbc.queryForMap("SELECT is_system FROM sys_role WHERE id = ?", id);
        if (SqlUtil.intOf(role.get("is_system"), 0) == 1) throw new BizException("系统内置角色不可删除");
        jdbc.update("UPDATE sys_role SET deleted_flag = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        permissions.invalidateAll();
    }

    public List<Long> roleMenus(Long roleId) {
        return jdbc.queryForList("SELECT menu_id FROM sys_role_menu WHERE role_id = ?", Long.class, roleId);
    }

    public List<Map<String, Object>> menuTree(int clientType) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id,parent_id,menu_name,menu_type,permission_code,route_path,icon,sort,visible
                FROM sys_menu WHERE status = 1 AND client_type = ? ORDER BY parent_id, sort, id
                """, clientType);
        Map<Long, Map<String, Object>> index = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> n = new LinkedHashMap<>();
            long id = SqlUtil.longOf(r.get("id"));
            n.put("id", id);
            n.put("parentId", SqlUtil.longOf(r.get("parent_id")));
            n.put("name", r.get("menu_name"));
            n.put("type", SqlUtil.intOf(r.get("menu_type"), 1));
            n.put("perm", SqlUtil.str(r.get("permission_code")));
            n.put("path", SqlUtil.str(r.get("route_path")));
            n.put("icon", SqlUtil.str(r.get("icon")));
            n.put("sort", SqlUtil.intOf(r.get("sort"), 0));
            n.put("visible", SqlUtil.intOf(r.get("visible"), 1));
            n.put("children", new ArrayList<Map<String, Object>>());
            index.put(id, n);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> n : index.values()) {
            Map<String, Object> parent = index.get(SqlUtil.longOf(n.get("parentId")));
            if (parent != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(n);
            } else {
                roots.add(n);
            }
        }
        return roots;
    }

    public Map<String, Object> tenants(String keyword, int pageNum, int pageSize) {
        if (!Ctx.isPlatform()) throw new BizException(403, "仅平台管理员可访问");
        StringBuilder where = new StringBuilder(" WHERE deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (tenant_name LIKE ? OR tenant_code LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM sys_tenant" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id,tenant_code,tenant_name,industry_type,contact_name,contact_phone,status,isolation_mode,
                       max_store,max_user,expire_at,created_at
                FROM sys_tenant
                """ + where + " ORDER BY id DESC LIMIT ? OFFSET ?", args.toArray());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            long tid = SqlUtil.longOf(r.get("id"));
            m.put("id", tid);
            m.put("tenantCode", r.get("tenant_code"));
            m.put("tenantName", r.get("tenant_name"));
            m.put("industryType", SqlUtil.intOf(r.get("industry_type"), 1));
            m.put("contactName", r.get("contact_name"));
            m.put("contactPhone", r.get("contact_phone"));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("maxStore", SqlUtil.intOf(r.get("max_store"), 5));
            m.put("maxUser", SqlUtil.intOf(r.get("max_user"), 50));
            m.put("expireAt", SqlUtil.normalize(r.get("expire_at")));
            m.put("createdAt", SqlUtil.normalize(r.get("created_at")));
            m.put("storeCount", jdbc.queryForObject("SELECT COUNT(*) FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0",
                    Long.class, tid));
            m.put("userCount", jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE tenant_id = ? AND deleted_flag = 0",
                    Long.class, tid));
            out.add(m);
        }
        return Map.of("total", total, "records", out);
    }

    @Transactional
    public Map<String, Object> createTenant(Map<String, Object> body) {
        if (!Ctx.isPlatform()) throw new BizException(403, "仅平台管理员可开通租户");
        String code = SqlUtil.str(body.get("tenantCode"));
        String name = SqlUtil.str(body.get("tenantName"));
        if (code.isBlank() || name.isBlank()) throw new BizException("租户编码与名称不能为空");
        Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM sys_tenant WHERE tenant_code = ? AND deleted_flag = 0",
                Long.class, code);
        if (exists != null && exists > 0) throw new BizException("租户编码已存在");
        long tid = idGen.next();
        jdbc.update("""
                INSERT INTO sys_tenant (id,tenant_code,tenant_name,short_name,industry_type,contact_name,contact_phone,
                    status,isolation_mode,max_store,max_user,expire_at,deleted_flag,created_at)
                VALUES (?,?,?,?,?,?,?,1,1,5,50,TIMESTAMPADD(YEAR, 1, CURRENT_TIMESTAMP),0,CURRENT_TIMESTAMP)
                """, tid, code, name, name, SqlUtil.intOf(body.get("industryType"), 1),
                SqlUtil.str(body.get("contactName")), SqlUtil.str(body.get("contactPhone")));
        // 复制模板租户角色与授权
        List<Map<String, Object>> roles = jdbc.queryForList("""
                SELECT id, role_code, role_name, role_type, data_scope FROM sys_role
                WHERE tenant_id = (SELECT MIN(tenant_id) FROM sys_role WHERE tenant_id > 0 AND deleted_flag = 0)
                  AND deleted_flag = 0
                """);
        Long hqRoleId = null;
        for (Map<String, Object> r : roles) {
            long rid = idGen.next();
            jdbc.update("""
                    INSERT INTO sys_role (id,tenant_id,role_code,role_name,role_type,data_scope,is_system,status,deleted_flag,created_at)
                    VALUES (?,?,?,?,?,?,1,1,0,CURRENT_TIMESTAMP)
                    """, rid, tid, r.get("role_code"), r.get("role_name"), r.get("role_type"), r.get("data_scope"));
            if ("HQ_ADMIN".equals(String.valueOf(r.get("role_code")))) hqRoleId = rid;
            List<Long> menuIds = jdbc.queryForList("SELECT menu_id FROM sys_role_menu WHERE role_id = ?",
                    Long.class, r.get("id"));
            for (Long mid : menuIds) {
                jdbc.update("INSERT INTO sys_role_menu (id,tenant_id,role_id,menu_id,created_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",
                        idGen.next(), tid, rid, mid);
            }
        }
        long adminId = idGen.next();
        String adminUsername = SqlUtil.str(body.get("adminUsername"));
        if (adminUsername.isBlank()) adminUsername = "admin" + code.toLowerCase();
        jdbc.update("""
                INSERT INTO sys_user (id,tenant_id,store_id,employee_no,username,password_hash,real_name,position,
                    is_platform_admin,status,deleted_flag,created_at)
                VALUES (?,?,0,'E0001',?,?,?,?,0,1,0,CURRENT_TIMESTAMP)
                """, adminId, tid, adminUsername,
                AuthService.ENCODER.encode(SqlUtil.str(body.get("adminPassword")).isBlank() ? "123456" : SqlUtil.str(body.get("adminPassword"))),
                SqlUtil.str(body.get("adminName")).isBlank() ? "总部管理员" : SqlUtil.str(body.get("adminName")), "总部管理员");
        if (hqRoleId != null) {
            jdbc.update("INSERT INTO sys_user_role (id,tenant_id,user_id,role_id,scope_type,scope_id,created_at) VALUES (?,?,?,?,1,0,CURRENT_TIMESTAMP)",
                    idGen.next(), tid, adminId, hqRoleId);
        }
        return Map.of("tenantId", tid, "adminUsername", adminUsername);
    }

    public void updateTenant(Long id, Map<String, Object> body) {
        if (!Ctx.isPlatform()) throw new BizException(403, "仅平台管理员可操作");
        jdbc.update("""
                UPDATE sys_tenant SET tenant_name = COALESCE(NULLIF(?,''),tenant_name),
                    status = ?, max_store = ?, max_user = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, SqlUtil.str(body.get("tenantName")), SqlUtil.intOf(body.get("status"), 1),
                SqlUtil.intOf(body.get("maxStore"), 5), SqlUtil.intOf(body.get("maxUser"), 50), id);
    }
}
