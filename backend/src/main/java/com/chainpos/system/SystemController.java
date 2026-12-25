package com.chainpos.system;

import com.chainpos.auth.AuthService;
import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/system")
public class SystemController {
    private final SystemService service;
    private final AuthService authService;

    public SystemController(SystemService service, AuthService authService) {
        this.service = service;
        this.authService = authService;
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
    public Result<Map<String, Object>> createUser(@RequestBody Map<String, Object> body) {
        return Result.ok(service.saveUser(body));
    }

    @PutMapping("/users/{id}")
    @RequirePerm("system:user:list")
    public Result<Map<String, Object>> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.put("id", id);
        return Result.ok(service.saveUser(body));
    }

    @DeleteMapping("/users/{id}")
    @RequirePerm("system:user:list")
    public Result<Void> deleteUser(@PathVariable Long id) {
        service.deleteUser(id);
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
    public Result<Map<String, Object>> createRole(@RequestBody Map<String, Object> body) {
        return Result.ok(service.saveRole(body));
    }

    @PutMapping("/roles/{id}")
    @RequirePerm("system:role:list")
    public Result<Map<String, Object>> updateRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.put("id", id);
        return Result.ok(service.saveRole(body));
    }

    @DeleteMapping("/roles/{id}")
    @RequirePerm("system:role:list")
    public Result<Void> deleteRole(@PathVariable Long id) {
        service.deleteRole(id);
        return Result.ok();
    }

    @GetMapping("/roles/{id}/menus")
    @RequirePerm("system:role:list")
    public Result<List<Long>> roleMenus(@PathVariable Long id) {
        return Result.ok(service.roleMenus(id));
    }

    @GetMapping("/menus")
    @RequirePerm("system:role:list")
    public Result<List<Map<String, Object>>> menus(@RequestParam(defaultValue = "1") int clientType) {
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
        return Result.ok(authService.stores());
    }
}
