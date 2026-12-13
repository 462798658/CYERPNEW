package com.chainpos.system;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.Result;
import com.chainpos.entity.SysRole;
import com.chainpos.entity.SysUser;
import com.chainpos.mapper.SysRoleMapper;
import com.chainpos.mapper.SysUserMapper;
import com.chainpos.security.PermissionService;
import com.chainpos.security.RequirePerm;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/system")
public class SystemController {
    private final SystemService service;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PermissionService permissionService;
    private final JdbcTemplate jdbc;

    public SystemController(SystemService service, SysUserMapper userMapper, SysRoleMapper roleMapper,
                            PermissionService permissionService, JdbcTemplate jdbc) {
        this.service = service;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.permissionService = permissionService;
        this.jdbc = jdbc;
    }

    @GetMapping("/users/page")
    @RequirePerm("system:user:list")
    public Result<Map<String, Object>> users(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Long storeId,
                                             @RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.users(keyword, storeId, pageNum, pageSize));
    }

    @PostMapping("/users")
    @RequirePerm("system:user:list")
    public Result<SysUser> createUser(@RequestBody Map<String, Object> body) {
        return Result.ok(service.saveUser(body));
    }

    @PutMapping("/users/{id}")
    @RequirePerm("system:user:list")
    public Result<SysUser> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.put("id", id);
        return Result.ok(service.saveUser(body));
    }

    @DeleteMapping("/users/{id}")
    @RequirePerm("system:user:list")
    public Result<Void> deleteUser(@PathVariable Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (user.getIsPlatformAdmin() != null && user.getIsPlatformAdmin() == 1) {
            throw new BizException("平台管理员不可删除");
        }
        user.setDeletedFlag(1);
        user.setDeletedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return Result.ok();
    }

    @PostMapping("/users/{id}/reset-password")
    @RequirePerm("system:user:list")
    public Result<Void> resetPassword(@PathVariable Long id) {
        service.resetPassword(id);
        return Result.ok();
    }

    @GetMapping("/roles")
    @RequirePerm("system:role:list")
    public Result<List<Map<String, Object>>> roles() {
        return Result.ok(service.roles());
    }

    @PostMapping("/roles")
    @RequirePerm("system:role:list")
    public Result<SysRole> createRole(@RequestBody Map<String, Object> body) {
        return Result.ok(service.saveRole(body));
    }

    @PutMapping("/roles/{id}")
    @RequirePerm("system:role:list")
    public Result<SysRole> updateRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.put("id", id);
        return Result.ok(service.saveRole(body));
    }

    @DeleteMapping("/roles/{id}")
    @RequirePerm("system:role:list")
    public Result<Void> deleteRole(@PathVariable Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException("角色不存在");
        }
        if (role.getIsSystem() != null && role.getIsSystem() == 1) {
            throw new BizException("系统内置角色不可删除");
        }
        role.setDeletedFlag(1);
        role.setDeletedAt(LocalDateTime.now());
        roleMapper.updateById(role);
        permissionService.invalidateAll();
        return Result.ok();
    }

    @GetMapping("/roles/{id}/menus")
    @RequirePerm("system:role:list")
    public Result<List<Long>> roleMenus(@PathVariable Long id) {
        return Result.ok(service.roleMenus(id));
    }

    @GetMapping("/menus")
    @RequirePerm("system:role:list")
    public Result<List<Map<String, Object>>> menuTree(@RequestParam(defaultValue = "1") int clientType) {
        return Result.ok(service.menuTree(clientType));
    }

    @GetMapping("/tenants/page")
    @RequirePerm("platform:tenant:list")
    public Result<Map<String, Object>> tenants(@RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.tenants(keyword, pageNum, pageSize));
    }

    @PostMapping("/tenants")
    @RequirePerm("platform:tenant:list")
    public Result<Map<String, Object>> createTenant(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createTenant(body));
    }

    @PutMapping("/tenants/{id}")
    @RequirePerm("platform:tenant:list")
    public Result<Void> updateTenant(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        service.updateTenant(id, body);
        return Result.ok();
    }

    @GetMapping("/stores/options")
    public Result<List<Map<String, Object>>> storeOptions() {
        List<Long> ids = Ctx.user() == null ? List.of() : Ctx.user().getStoreIds();
        if (Ctx.isPlatform()) {
            return Result.ok(normalizeStores(jdbc.queryForList("""
                    SELECT id, store_code, store_name, tenant_id
                    FROM sys_store WHERE deleted_flag = 0 AND status <> 3 ORDER BY id
                    """)));
        }
        if (ids == null || ids.isEmpty()) {
            return Result.ok(List.of());
        }
        String in = String.join(",", Collections.nCopies(ids.size(), "?"));
        return Result.ok(normalizeStores(jdbc.queryForList("""
                SELECT id, store_code, store_name, tenant_id
                FROM sys_store WHERE deleted_flag = 0 AND id IN (%s) ORDER BY id
                """.formatted(in), ids.toArray())));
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
}
