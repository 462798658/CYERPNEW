package com.chainpos.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chainpos.auth.AuthService;
import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.entity.*;
import com.chainpos.mapper.*;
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
    private final PermissionService permissionService;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserStoreMapper userStoreMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysTenantMapper tenantMapper;
    private final SysOperLogMapper operLogMapper;

    public SystemService(JdbcTemplate jdbc, IdGen idGen, PermissionService permissionService,
                         SysUserMapper userMapper, SysRoleMapper roleMapper,
                         SysUserRoleMapper userRoleMapper, SysUserStoreMapper userStoreMapper,
                         SysRoleMenuMapper roleMenuMapper, SysTenantMapper tenantMapper,
                         SysOperLogMapper operLogMapper) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.permissionService = permissionService;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.userStoreMapper = userStoreMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.tenantMapper = tenantMapper;
        this.operLogMapper = operLogMapper;
    }

    // ---------------- 用户 ----------------
    public Map<String, Object> users(String keyword, Long storeId, int pageNum, int pageSize) {
        Long tenantId = Ctx.isPlatform() ? null : Ctx.tenantId();
        StringBuilder sql = new StringBuilder("""
                SELECT u.id, u.employee_no, u.username, u.real_name, u.phone_cipher, u.position,
                       u.status, u.store_id, u.is_platform_admin, u.last_login_at, u.created_at
                FROM sys_user u WHERE u.deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>();
        if (tenantId != null) {
            sql.append(" AND u.tenant_id = ?");
            args.add(tenantId);
        }
        if (Ctx.isStoreScoped()) {
            List<Long> ids = Ctx.user().getStoreIds();
            if (ids == null || ids.isEmpty()) {
                return Map.of("total", 0, "records", List.of());
            }
            sql.append(" AND u.store_id IN (").append(String.join(",", Collections.nCopies(ids.size(), "?"))).append(")");
            args.addAll(ids);
        } else if (storeId != null && storeId > 0) {
            sql.append(" AND u.store_id = ?");
            args.add(storeId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE ? OR u.real_name LIKE ? OR u.employee_no LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM (" + sql + ") t", Long.class, args.toArray());
        sql.append(" ORDER BY u.id DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = new ArrayList<>(jdbc.queryForList(sql.toString(), args.toArray()));
        for (Map<String, Object> row : rows) {
            Long uid = ((Number) row.get("id")).longValue();
            row.put("roleNames", jdbc.queryForList("""
                    SELECT r.role_name FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id
                    WHERE ur.user_id = ?
                    """, String.class, uid));
            row.put("roleIds", jdbc.queryForList("SELECT role_id FROM sys_user_role WHERE user_id = ?",
                    Long.class, uid));
            row.put("storeName", jdbc.query("SELECT store_name FROM sys_store WHERE id = ?",
                    rs -> rs.next() ? rs.getString(1) : "", row.get("store_id")));
        }
        return Map.of("total", total, "records", rows);
    }

    @Transactional
    public SysUser saveUser(Map<String, Object> body) {
        Long id = toLong(body.get("id"));
        String username = str(body.get("username"));
        String realName = str(body.get("realName"));
        if (username.isBlank() || realName.isBlank()) {
            throw new BizException("账号与姓名不能为空");
        }
        SysUser user;
        boolean create = id == null || id == 0;
        if (create) {
            user = new SysUser();
            user.setTenantId(Ctx.tenantId());
            user.setUsername(username);
            user.setEmployeeNo(str(body.getOrDefault("employeeNo", "E" + System.currentTimeMillis())));
            String pwd = body.get("password") == null ? "123456" : String.valueOf(body.get("password"));
            user.setPasswordHash(AuthService.ENCODER.encode(pwd));
            user.setStatus(1);
            user.setDeletedFlag(0);
            user.setCreatedAt(LocalDateTime.now());
        } else {
            user = userMapper.selectById(id);
            if (user == null) {
                throw new BizException("用户不存在");
            }
        }
        user.setRealName(realName);
        user.setPosition(str(body.get("position")));
        user.setPhoneCipher(str(body.get("phone")));
        user.setStatus(body.get("status") == null ? 1 : Integer.parseInt(String.valueOf(body.get("status"))));
        user.setRemark(str(body.get("remark")));
        Long storeId = toLong(body.get("storeId"));
        if (Ctx.isStoreScoped()) {
            storeId = Ctx.currentStoreId();
        }
        user.setStoreId(storeId == null ? 0L : storeId);
        user.setUpdatedAt(LocalDateTime.now());
        user.setUpdatedBy(Ctx.userId());
        if (create) {
            userMapper.insert(user);
        } else {
            userMapper.updateById(user);
        }
        if (body.get("roleIds") instanceof List<?> list) {
            jdbc.update("DELETE FROM sys_user_role WHERE user_id = ?", user.getId());
            for (Object rid : list) {
                SysUserRole ur = new SysUserRole();
                ur.setId(idGen.next());
                ur.setTenantId(user.getTenantId());
                ur.setUserId(user.getId());
                ur.setRoleId(toLong(rid));
                ur.setScopeType(1);
                ur.setScopeId(0L);
                ur.setCreatedAt(LocalDateTime.now());
                userRoleMapper.insert(ur);
            }
        }
        if (body.get("storeIds") instanceof List<?> stores) {
            jdbc.update("DELETE FROM sys_user_store WHERE user_id = ?", user.getId());
            for (Object sid : stores) {
                SysUserStore us = new SysUserStore();
                us.setId(idGen.next());
                us.setTenantId(user.getTenantId());
                us.setUserId(user.getId());
                us.setStoreId(toLong(sid));
                us.setIsDefault(Objects.equals(toLong(sid), user.getStoreId()) ? 1 : 0);
                us.setCreatedAt(LocalDateTime.now());
                userStoreMapper.insert(us);
            }
        } else if (user.getStoreId() != null && user.getStoreId() > 0) {
            Long cnt = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user_store WHERE user_id = ?",
                    Long.class, user.getId());
            if (cnt == null || cnt == 0) {
                SysUserStore us = new SysUserStore();
                us.setId(idGen.next());
                us.setTenantId(user.getTenantId());
                us.setUserId(user.getId());
                us.setStoreId(user.getStoreId());
                us.setIsDefault(1);
                us.setCreatedAt(LocalDateTime.now());
                userStoreMapper.insert(us);
            }
        }
        permissionService.invalidate(user.getId());
        return user;
    }

    public void resetPassword(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        user.setPasswordHash(AuthService.ENCODER.encode("123456"));
        userMapper.updateById(user);
    }

    // ---------------- 角色 ----------------
    public List<Map<String, Object>> roles() {
        List<Map<String, Object>> list = new ArrayList<>(jdbc.queryForList("""
                SELECT r.id, r.role_code, r.role_name, r.role_type, r.data_scope, r.is_system,
                       r.status, r.remark, r.created_at,
                       (SELECT COUNT(*) FROM sys_user_role ur WHERE ur.role_id = r.id) AS user_count
                FROM sys_role r WHERE r.tenant_id = ? AND r.deleted_flag = 0 ORDER BY r.role_type, r.id
                """, Ctx.tenantId()));
        for (Map<String, Object> r : list) {
            r.put("menuCount", jdbc.queryForObject("SELECT COUNT(*) FROM sys_role_menu WHERE role_id = ?",
                    Long.class, r.get("id")));
        }
        return list;
    }

    @Transactional
    public SysRole saveRole(Map<String, Object> body) {
        Long id = toLong(body.get("id"));
        SysRole role = id == null || id == 0 ? new SysRole() : roleMapper.selectById(id);
        if (role == null) {
            throw new BizException("角色不存在");
        }
        if (role.getIsSystem() != null && role.getIsSystem() == 1 && id != null && id > 0) {
            // 内置角色允许改名与授权，不允许删除
        }
        role.setTenantId(Ctx.tenantId());
        role.setRoleCode(str(body.get("roleCode")).isBlank()
                ? "ROLE_" + System.currentTimeMillis() : str(body.get("roleCode")));
        role.setRoleName(str(body.get("roleName")));
        role.setRoleType(body.get("roleType") == null ? 3 : Integer.parseInt(String.valueOf(body.get("roleType"))));
        role.setDataScope(body.get("dataScope") == null ? 5 : Integer.parseInt(String.valueOf(body.get("dataScope"))));
        role.setStatus(1);
        role.setRemark(str(body.get("remark")));
        role.setDeletedFlag(0);
        role.setCreatedAt(LocalDateTime.now());
        if (id == null || id == 0) {
            roleMapper.insert(role);
        } else {
            roleMapper.updateById(role);
        }
        if (body.get("menuIds") instanceof List<?> menus) {
            jdbc.update("DELETE FROM sys_role_menu WHERE role_id = ?", role.getId());
            for (Object mid : menus) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setId(idGen.next());
                rm.setTenantId(Ctx.tenantId());
                rm.setRoleId(role.getId());
                rm.setMenuId(toLong(mid));
                rm.setCreatedAt(LocalDateTime.now());
                roleMenuMapper.insert(rm);
            }
            permissionService.invalidateAll();
        }
        return role;
    }

    public List<Long> roleMenus(Long roleId) {
        return jdbc.queryForList("SELECT menu_id FROM sys_role_menu WHERE role_id = ?", Long.class, roleId);
    }

    public List<Map<String, Object>> menuTree(int clientType) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, parent_id, menu_name, menu_type, permission_code, route_path, icon, sort, visible
                FROM sys_menu WHERE status = 1 AND client_type = ? ORDER BY sort, id
                """, clientType);
        Map<Long, Map<String, Object>> idx = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("id", ((Number) r.get("id")).longValue());
            n.put("parentId", ((Number) r.get("parent_id")).longValue());
            n.put("name", r.get("menu_name"));
            n.put("type", r.get("menu_type"));
            n.put("perm", r.get("permission_code") == null ? "" : r.get("permission_code"));
            n.put("path", r.get("route_path") == null ? "" : r.get("route_path"));
            n.put("icon", r.get("icon") == null ? "" : r.get("icon"));
            n.put("sort", r.get("sort"));
            n.put("visible", r.get("visible"));
            n.put("children", new ArrayList<Map<String, Object>>());
            idx.put(((Number) r.get("id")).longValue(), n);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> n : idx.values()) {
            long pid = ((Number) n.get("parentId")).longValue();
            Map<String, Object> p = idx.get(pid);
            if (p != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> ch = (List<Map<String, Object>>) p.get("children");
                ch.add(n);
            } else {
                roots.add(n);
            }
        }
        return roots;
    }

    // ---------------- 租户 ----------------
    public Map<String, Object> tenants(String keyword, int pageNum, int pageSize) {
        if (!Ctx.isPlatform()) {
            throw new BizException(403, "仅平台管理员可访问");
        }
        StringBuilder where = new StringBuilder(" WHERE deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (tenant_name LIKE ? OR tenant_code LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM sys_tenant" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = new ArrayList<>(jdbc.queryForList("""
                SELECT id, tenant_code, tenant_name, industry_type, contact_name, contact_phone,
                       status, isolation_mode, expire_at, max_store, max_user, created_at
                FROM sys_tenant
                """ + where + " ORDER BY id DESC LIMIT ? OFFSET ?", args.toArray()));
        for (Map<String, Object> r : rows) {
            Long tid = ((Number) r.get("id")).longValue();
            r.put("storeCount", jdbc.queryForObject("SELECT COUNT(*) FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0",
                    Long.class, tid));
            r.put("userCount", jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE tenant_id = ? AND deleted_flag = 0",
                    Long.class, tid));
        }
        return Map.of("total", total, "records", rows);
    }

    @Transactional
    public Map<String, Object> createTenant(Map<String, Object> body) {
        if (!Ctx.isPlatform()) {
            throw new BizException(403, "仅平台管理员可开通租户");
        }
        String code = str(body.get("tenantCode"));
        String name = str(body.get("tenantName"));
        if (code.isBlank() || name.isBlank()) {
            throw new BizException("租户编码与名称不能为空");
        }
        Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM sys_tenant WHERE tenant_code = ? AND deleted_flag = 0",
                Long.class, code);
        if (exists != null && exists > 0) {
            throw new BizException("租户编码已存在");
        }
        SysTenant tenant = new SysTenant();
        tenant.setId(idGen.next());
        tenant.setTenantCode(code);
        tenant.setTenantName(name);
        tenant.setShortName(name);
        tenant.setIndustryType(body.get("industryType") == null ? 1 : Integer.parseInt(String.valueOf(body.get("industryType"))));
        tenant.setContactName(str(body.get("contactName")));
        tenant.setContactPhone(str(body.get("contactPhone")));
        tenant.setStatus(1);
        tenant.setIsolationMode(1);
        tenant.setDbKey("default");
        tenant.setMaxStore(5);
        tenant.setMaxUser(50);
        tenant.setExpireAt(LocalDateTime.now().plusYears(1));
        tenant.setCreatedAt(LocalDateTime.now());
        tenantMapper.insert(tenant);

        // 复制模板租户（演示租户 1001）的角色与授权，实现开箱即用
        Long templateTenant = jdbc.query("SELECT MIN(tenant_id) FROM sys_role WHERE tenant_id > 0 AND deleted_flag = 0",
                rs -> rs.next() ? rs.getLong(1) : null);
        List<Map<String, Object>> templates = templateTenant == null ? List.of()
                : jdbc.queryForList("SELECT id, role_code, role_name, role_type, data_scope FROM sys_role WHERE tenant_id = ? AND deleted_flag = 0",
                templateTenant);
        for (Map<String, Object> t : templates) {
            SysRole role = new SysRole();
            role.setId(idGen.next());
            role.setTenantId(tenant.getId());
            role.setRoleCode((String) t.get("role_code"));
            role.setRoleName((String) t.get("role_name"));
            role.setRoleType(((Number) t.get("role_type")).intValue());
            role.setDataScope(((Number) t.get("data_scope")).intValue());
            role.setIsSystem(1);
            role.setStatus(1);
            role.setDeletedFlag(0);
            role.setCreatedAt(LocalDateTime.now());
            roleMapper.insert(role);
            List<Long> menuIds = jdbc.queryForList("SELECT menu_id FROM sys_role_menu WHERE role_id = ?",
                    Long.class, t.get("id"));
            for (Long mid : menuIds) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setId(idGen.next());
                rm.setTenantId(tenant.getId());
                rm.setRoleId(role.getId());
                rm.setMenuId(mid);
                rm.setCreatedAt(LocalDateTime.now());
                roleMenuMapper.insert(rm);
            }
        }
        // 创建总部管理员
        SysUser admin = new SysUser();
        admin.setId(idGen.next());
        admin.setTenantId(tenant.getId());
        admin.setStoreId(0L);
        admin.setEmployeeNo("E0001");
        admin.setUsername(str(body.getOrDefault("adminUsername", "admin" + code)));
        admin.setPasswordHash(AuthService.ENCODER.encode(
                str(body.getOrDefault("adminPassword", "123456"))));
        admin.setRealName(str(body.getOrDefault("adminName", "总部管理员")));
        admin.setPosition("总部管理员");
        admin.setIsPlatformAdmin(0);
        admin.setStatus(1);
        admin.setDeletedFlag(0);
        admin.setCreatedAt(LocalDateTime.now());
        userMapper.insert(admin);
        Long hqRoleId = jdbc.query("SELECT id FROM sys_role WHERE tenant_id = ? AND role_code = 'HQ_ADMIN'",
                rs -> rs.next() ? rs.getLong(1) : null, tenant.getId());
        if (hqRoleId != null) {
            SysUserRole ur = new SysUserRole();
            ur.setId(idGen.next());
            ur.setTenantId(tenant.getId());
            ur.setUserId(admin.getId());
            ur.setRoleId(hqRoleId);
            ur.setScopeType(1);
            ur.setScopeId(0L);
            ur.setCreatedAt(LocalDateTime.now());
            userRoleMapper.insert(ur);
        }
        return Map.of("tenantId", tenant.getId(), "adminUsername", admin.getUsername());
    }

    public void updateTenant(Long id, Map<String, Object> body) {
        if (!Ctx.isPlatform()) {
            throw new BizException(403, "仅平台管理员可操作");
        }
        SysTenant tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw new BizException("租户不存在");
        }
        if (body.get("tenantName") != null) {
            tenant.setTenantName(str(body.get("tenantName")));
        }
        if (body.get("status") != null) {
            tenant.setStatus(Integer.parseInt(String.valueOf(body.get("status"))));
        }
        if (body.get("maxStore") != null) {
            tenant.setMaxStore(Integer.parseInt(String.valueOf(body.get("maxStore"))));
        }
        if (body.get("maxUser") != null) {
            tenant.setMaxUser(Integer.parseInt(String.valueOf(body.get("maxUser"))));
        }
        tenant.setUpdatedAt(LocalDateTime.now());
        tenantMapper.updateById(tenant);
    }

    public void saveOperLog(String module, String action, String uri, String method) {
        Ctx.LoginUser u = Ctx.user();
        if (u == null) {
            return;
        }
        SysOperLog log = new SysOperLog();
        log.setId(idGen.next());
        log.setTenantId(u.getTenantId());
        log.setStoreId(Ctx.currentStoreId());
        log.setUserId(u.getUserId());
        log.setUserName(u.getUserName());
        log.setModule(module);
        log.setAction(action);
        log.setOperType("UPDATE");
        log.setRequestUri(uri);
        log.setHttpMethod(method);
        log.setResultCode(0);
        log.setIp("");
        log.setUa("");
        log.setDurationMs(0);
        log.setCreatedAt(LocalDateTime.now());
        operLogMapper.insert(log);
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private Long toLong(Object v) {
        if (v == null) {
            return 0L;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
