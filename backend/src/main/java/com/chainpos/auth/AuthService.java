package com.chainpos.auth;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.JwtUtil;
import com.chainpos.security.PermissionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AuthService {
    public static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private final JdbcTemplate jdbc;
    private final JwtUtil jwtUtil;
    private final PermissionService permissions;
    private final IdGen idGen;

    public AuthService(JdbcTemplate jdbc, JwtUtil jwtUtil, PermissionService permissions, IdGen idGen) {
        this.jdbc = jdbc;
        this.jwtUtil = jwtUtil;
        this.permissions = permissions;
        this.idGen = idGen;
    }

    public Map<String, Object> login(String username, String password, String tenantCode, HttpServletRequest request) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BizException("请输入账号与密码");
        }
        List<Map<String, Object>> users = jdbc.queryForList("""
                SELECT id, tenant_id, store_id, username, password_hash, real_name, status, is_platform_admin
                FROM sys_user WHERE username = ? AND deleted_flag = 0 ORDER BY id
                """, username.trim());
        if (tenantCode != null && !tenantCode.isBlank()) {
            Long tid = jdbc.query("SELECT id FROM sys_tenant WHERE tenant_code = ? AND deleted_flag = 0",
                    rs -> rs.next() ? rs.getLong(1) : null, tenantCode.trim());
            if (tid == null) throw new BizException("租户编码不存在");
            long t = tid;
            users = users.stream().filter(u -> SqlUtil.longOf(u.get("tenant_id")) == t).toList();
        }
        if (users.isEmpty()) throw new BizException(401, "账号或密码错误");
        if (users.size() > 1) throw new BizException(401, "该账号存在于多个租户，请填写租户编码");
        Map<String, Object> user = users.get(0);
        if (SqlUtil.intOf(user.get("status"), 1) == 0) throw new BizException(401, "账号已停用");
        if (!passwordOk(password, SqlUtil.str(user.get("password_hash")))) {
            logLogin(user, false, "密码错误", request);
            throw new BizException(401, "账号或密码错误");
        }

        long userId = SqlUtil.longOf(user.get("id"));
        long tenantId = SqlUtil.longOf(user.get("tenant_id"));
        boolean platform = SqlUtil.intOf(user.get("is_platform_admin"), 0) == 1;
        List<Map<String, Object>> roles = jdbc.queryForList("""
                SELECT r.id, r.role_code, r.role_name, r.role_type, r.data_scope
                FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id
                WHERE ur.user_id = ? AND r.status = 1 AND r.deleted_flag = 0
                ORDER BY r.role_type DESC, r.id LIMIT 1
                """, userId);
        if (roles.isEmpty() && !platform) throw new BizException(401, "账号未分配角色，请联系管理员");
        Map<String, Object> role = roles.isEmpty() ? Map.of() : roles.get(0);
        int roleType = SqlUtil.intOf(role.get("role_type"), 2);
        int scope = platform ? 1 : SqlUtil.intOf(role.get("data_scope"), 5);

        Ctx.LoginUser lu = new Ctx.LoginUser();
        lu.setUserId(userId);
        lu.setTenantId(tenantId);
        lu.setStoreId(SqlUtil.longOf(user.get("store_id")));
        lu.setUserName(SqlUtil.str(user.get("real_name")));
        lu.setPlatformAdmin(platform);
        lu.setDataScope(scope);
        lu.setClientType(platform ? 1 : (roleType == 3 ? 2 : 1));
        lu.setRoleCode(SqlUtil.str(role.get("role_code")));
        lu.setStoreIds(loadStoreIds(userId, tenantId, scope));
        lu.setTenantName(jdbc.query("SELECT tenant_name FROM sys_tenant WHERE id = ?",
                rs -> rs.next() ? rs.getString(1) : "平台", tenantId));
        if (lu.getStoreId() == null || lu.getStoreId() == 0) {
            lu.setStoreId(lu.getStoreIds().isEmpty() ? 0L : lu.getStoreIds().get(0));
        }

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("tenantId", tenantId);
        claims.put("storeId", lu.getStoreId());
        claims.put("storeIds", lu.getStoreIds());
        claims.put("scope", scope);
        claims.put("roleCode", lu.getRoleCode());
        claims.put("client", lu.getClientType());
        claims.put("platform", platform);
        claims.put("name", lu.getUserName());
        claims.put("tenantName", lu.getTenantName());
        String token = jwtUtil.create(claims, userId);

        jdbc.update("UPDATE sys_user SET last_login_at = ? WHERE id = ?", LocalDateTime.now(), userId);
        logLogin(user, true, "", request);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", token);
        out.put("user", profile(lu));
        return out;
    }

    private List<Long> loadStoreIds(long userId, long tenantId, int scope) {
        if (scope <= 2) {
            return jdbc.queryForList("SELECT id FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0 AND status <> 3",
                    Long.class, tenantId);
        }
        List<Long> ids = jdbc.queryForList("SELECT store_id FROM sys_user_store WHERE user_id = ?", Long.class, userId);
        if (ids.isEmpty()) {
            Long sid = jdbc.queryForObject("SELECT store_id FROM sys_user WHERE id = ?", Long.class, userId);
            if (sid != null && sid > 0) ids = List.of(sid);
        }
        return ids;
    }

    public Map<String, Object> me() {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) throw new BizException(401, "未登录");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", profile(u));
        out.put("stores", stores());
        out.put("permissions", new ArrayList<>(u.isPlatformAdmin() ? List.of("*") : permissions.perms(u.getUserId())));
        return out;
    }

    public List<Map<String, Object>> stores() {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) return List.of();
        List<Map<String, Object>> rows;
        if (u.isPlatformAdmin()) {
            rows = jdbc.queryForList("SELECT id, store_code, store_name, tenant_id FROM sys_store WHERE deleted_flag = 0 AND status <> 3 ORDER BY id");
        } else if (u.getStoreIds().isEmpty()) {
            return List.of();
        } else {
            String in = String.join(",", Collections.nCopies(u.getStoreIds().size(), "?"));
            rows = jdbc.queryForList("SELECT id, store_code, store_name, tenant_id FROM sys_store WHERE deleted_flag = 0 AND id IN ("
                    + in + ") ORDER BY id", u.getStoreIds().toArray());
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("storeCode", r.get("store_code"));
            m.put("storeName", r.get("store_name"));
            m.put("tenantId", SqlUtil.longOf(r.get("tenant_id")));
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> profile(Ctx.LoginUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", u.getUserId());
        m.put("userName", u.getUserName());
        m.put("tenantId", u.getTenantId());
        m.put("tenantName", u.getTenantName());
        m.put("storeId", u.getStoreId());
        m.put("platformAdmin", u.isPlatformAdmin());
        m.put("dataScope", u.getDataScope());
        m.put("storeIds", u.getStoreIds());
        m.put("clientType", u.getClientType());
        m.put("roleCode", u.getRoleCode());
        return m;
    }

    public void changePassword(String oldPassword, String newPassword) {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) throw new BizException(401, "未登录");
        String hash = jdbc.queryForObject("SELECT password_hash FROM sys_user WHERE id = ?", String.class, u.getUserId());
        if (!passwordOk(oldPassword, hash)) throw new BizException("原密码不正确");
        jdbc.update("UPDATE sys_user SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                ENCODER.encode(newPassword), u.getUserId());
    }

    private boolean passwordOk(String raw, String hash) {
        if (hash == null) return false;
        if (hash.startsWith("$2")) return ENCODER.matches(raw, hash);
        return raw.equals(hash.replace("{plain}", ""));
    }

    private void logLogin(Map<String, Object> user, boolean success, String reason, HttpServletRequest request) {
        jdbc.update("""
                INSERT INTO sys_login_log (id,tenant_id,user_id,username,success,fail_reason,ip,device_info,created_at)
                VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                """, idGen.next(), SqlUtil.longOf(user.get("tenant_id")),
                SqlUtil.longOf(user.get("id")), SqlUtil.str(user.get("username")), success ? 1 : 0, reason,
                request.getRemoteAddr(), SqlUtil.str(request.getHeader("User-Agent")));
    }
}
