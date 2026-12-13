package com.chainpos.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.entity.SysLoginLog;
import com.chainpos.entity.SysUser;
import com.chainpos.mapper.SysLoginLogMapper;
import com.chainpos.mapper.SysUserMapper;
import com.chainpos.security.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AuthService {
    public static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private final SysUserMapper userMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final JdbcTemplate jdbc;
    private final JwtUtil jwtUtil;
    private final com.chainpos.security.PermissionService permissionService;

    public AuthService(SysUserMapper userMapper, SysLoginLogMapper loginLogMapper,
                       JdbcTemplate jdbc, JwtUtil jwtUtil,
                       com.chainpos.security.PermissionService permissionService) {
        this.userMapper = userMapper;
        this.loginLogMapper = loginLogMapper;
        this.jdbc = jdbc;
        this.jwtUtil = jwtUtil;
        this.permissionService = permissionService;
    }

    public Map<String, Object> login(String username, String password, String tenantCode, HttpServletRequest request) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BizException("请输入账号与密码");
        }
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username.trim())
                .eq(SysUser::getDeletedFlag, 0));
        if (tenantCode != null && !tenantCode.isBlank()) {
            Long tid = jdbc.query("SELECT id FROM sys_tenant WHERE tenant_code = ? AND deleted_flag = 0",
                    rs -> rs.next() ? rs.getLong(1) : null, tenantCode.trim());
            if (tid == null) {
                throw new BizException("租户编码不存在");
            }
            users = users.stream().filter(u -> Objects.equals(u.getTenantId(), tid)).toList();
        }
        if (users.isEmpty()) {
            throw new BizException(401, "账号或密码错误");
        }
        if (users.size() > 1) {
            throw new BizException(401, "该账号存在于多个租户，请填写租户编码");
        }
        SysUser user = users.get(0);
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(401, "账号已停用");
        }
        String hash = user.getPasswordHash();
        boolean ok = hash != null && (hash.startsWith("$2") ? ENCODER.matches(password, hash)
                : password.equals(hash.replace("{plain}", "")));
        if (!ok) {
            logLogin(user, false, "密码错误", request);
            throw new BizException(401, "账号或密码错误");
        }

        List<Map<String, Object>> roles = jdbc.queryForList("""
                SELECT r.id, r.role_code, r.role_name, r.role_type, r.data_scope
                FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id
                WHERE ur.user_id = ? AND r.status = 1 AND r.deleted_flag = 0
                ORDER BY r.role_type DESC, r.id
                """, user.getId());
        if (roles.isEmpty() && (user.getIsPlatformAdmin() == null || user.getIsPlatformAdmin() == 0)) {
            throw new BizException(401, "账号未分配角色，请联系管理员");
        }
        Map<String, Object> role = roles.isEmpty() ? Map.of() : roles.get(0);
        int roleType = role.get("role_type") == null ? 2 : ((Number) role.get("role_type")).intValue();
        int scope = role.get("data_scope") == null ? 5 : ((Number) role.get("data_scope")).intValue();
        boolean platform = user.getIsPlatformAdmin() != null && user.getIsPlatformAdmin() == 1;

        Ctx.LoginUser lu = new Ctx.LoginUser();
        lu.setUserId(user.getId());
        lu.setTenantId(user.getTenantId());
        lu.setStoreId(user.getStoreId());
        lu.setUserName(user.getRealName());
        lu.setPlatformAdmin(platform);
        lu.setDataScope(platform ? 1 : scope);
        lu.setClientType(platform ? 1 : (roleType == 3 ? 2 : 1));
        if (role.get("id") != null) {
            lu.setRoleId(((Number) role.get("id")).longValue());
            lu.setRoleCode((String) role.get("role_code"));
        }
        lu.setStoreIds(loadStoreIds(user, platform ? 1 : scope));
        if (user.getTenantId() != null && user.getTenantId() > 0) {
            List<String> names = jdbc.queryForList("SELECT tenant_name FROM sys_tenant WHERE id = ?",
                    String.class, user.getTenantId());
            lu.setTenantName(names.isEmpty() ? "" : names.get(0));
        } else {
            lu.setTenantName("平台");
        }
        if (lu.getStoreId() == null || lu.getStoreId() == 0) {
            lu.setStoreId(lu.getStoreIds().isEmpty() ? 0L : lu.getStoreIds().get(0));
        }
        String token = jwtUtil.create(lu);

        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp(clientIp(request));
        userMapper.updateById(user);
        logLogin(user, true, "", request);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", token);
        out.put("user", profile(lu));
        return out;
    }

    private List<Long> loadStoreIds(SysUser user, int scope) {
        if (scope <= 2) {
            return jdbc.queryForList("SELECT id FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0 AND status <> 3",
                    Long.class, user.getTenantId());
        }
        List<Long> ids = jdbc.queryForList("SELECT store_id FROM sys_user_store WHERE user_id = ?",
                Long.class, user.getId());
        if (ids.isEmpty() && user.getStoreId() != null && user.getStoreId() > 0) {
            ids = List.of(user.getStoreId());
        }
        return ids;
    }

    private Map<String, Object> profile(Ctx.LoginUser u) {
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

    public Map<String, Object> me() {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) {
            throw new BizException(401, "未登录");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", profile(u));
        out.put("stores", stores());
        out.put("permissions", new ArrayList<>(permissionService.perms(u.getUserId())));
        return out;
    }

    public List<Map<String, Object>> stores() {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) {
            return List.of();
        }
        if (u.isPlatformAdmin()) {
            return normalizeStores(jdbc.queryForList("""
                    SELECT s.id, s.store_code, s.store_name, s.tenant_id
                    FROM sys_store s WHERE s.deleted_flag = 0 AND s.status <> 3 ORDER BY s.id
                    """));
        }
        if (u.getStoreIds() == null || u.getStoreIds().isEmpty()) {
            return List.of();
        }
        String in = String.join(",", Collections.nCopies(u.getStoreIds().size(), "?"));
        return normalizeStores(jdbc.queryForList("""
                SELECT s.id, s.store_code, s.store_name, s.tenant_id
                FROM sys_store s WHERE s.deleted_flag = 0 AND s.id IN (%s) ORDER BY s.id
                """.formatted(in), u.getStoreIds().toArray()));
    }

    private List<Map<String, Object>> normalizeStores(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", ((Number) r.get("id")).longValue());
            m.put("storeCode", r.get("store_code"));
            m.put("storeName", r.get("store_name"));
            m.put("tenantId", ((Number) r.get("tenant_id")).longValue());
            out.add(m);
        }
        return out;
    }

    private void logLogin(SysUser user, boolean success, String reason, HttpServletRequest request) {
        SysLoginLog log = new SysLoginLog();
        log.setTenantId(user.getTenantId() == null ? 0L : user.getTenantId());
        log.setUserId(user.getId());
        log.setUsername(user.getUsername());
        log.setLoginType(1);
        log.setSuccess(success ? 1 : 0);
        log.setFailReason(reason);
        log.setIp(clientIp(request));
        log.setDeviceInfo(request.getHeader("User-Agent") == null ? "" : request.getHeader("User-Agent"));
        log.setCreatedAt(LocalDateTime.now());
        loginLogMapper.insert(log);
    }

    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        return ip == null ? request.getRemoteAddr() : ip.split(",")[0];
    }
}
