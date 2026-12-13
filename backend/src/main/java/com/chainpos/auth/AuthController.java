package com.chainpos.auth;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.Result;
import com.chainpos.entity.SysUser;
import com.chainpos.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final MenuService menuService;
    private final SysUserMapper userMapper;

    public AuthController(AuthService authService, MenuService menuService, SysUserMapper userMapper) {
        this.authService = authService;
        this.menuService = menuService;
        this.userMapper = userMapper;
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body, HttpServletRequest request) {
        return Result.ok(authService.login(body.get("username"), body.get("password"),
                body.get("tenantCode"), request));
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
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        SysUser user = userMapper.selectById(Ctx.userId());
        if (user == null) {
            throw new BizException("账号不存在");
        }
        String oldPwd = body.getOrDefault("oldPassword", "");
        String newPwd = body.getOrDefault("newPassword", "");
        if (newPwd.length() < 6) {
            throw new BizException("新密码至少 6 位");
        }
        if (!AuthService.ENCODER.matches(oldPwd, user.getPasswordHash())) {
            throw new BizException("原密码错误");
        }
        user.setPasswordHash(AuthService.ENCODER.encode(newPwd));
        userMapper.updateById(user);
        return Result.ok();
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.ok();
    }
}
