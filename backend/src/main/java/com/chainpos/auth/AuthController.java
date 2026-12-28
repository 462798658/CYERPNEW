package com.chainpos.auth;

import com.chainpos.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final MenuService menuService;

    public AuthController(AuthService authService, MenuService menuService) {
        this.authService = authService;
        this.menuService = menuService;
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return Result.ok(authService.login(str(body.get("username")), str(body.get("password")),
                str(body.get("tenantCode")), request));
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        return Result.ok(authService.me());
    }

    @GetMapping("/menus")
    public Result<List<Map<String, Object>>> menus() {
        return Result.ok(menuService.tree());
    }

    @GetMapping("/stores")
    public Result<List<Map<String, Object>>> stores() {
        return Result.ok(authService.stores());
    }

    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestBody Map<String, Object> body) {
        authService.changePassword(str(body.get("oldPassword")), str(body.get("newPassword")));
        return Result.ok();
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.ok();
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
