package com.chainpos.security;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtUtil jwtUtil;
    private final PermissionService permissionService;

    public AuthInterceptor(JwtUtil jwtUtil, PermissionService permissionService) {
        this.jwtUtil = jwtUtil;
        this.permissionService = permissionService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        if (!uri.startsWith("/api/") || uri.startsWith("/api/auth/login") || uri.startsWith("/api/health")) {
            return true;
        }
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new BizException(401, "未登录或登录已过期");
        }
        Ctx.LoginUser user;
        try {
            user = jwtUtil.parse(auth.substring(7));
        } catch (Exception e) {
            throw new BizException(401, "登录状态无效，请重新登录");
        }
        Ctx.set(user);
        String storeHeader = request.getHeader("X-Store-Id");
        if (storeHeader != null && !storeHeader.isBlank()) {
            try {
                long sid = Long.parseLong(storeHeader);
                if (sid > 0 && Ctx.hasStore(sid)) {
                    Ctx.setSelectedStore(sid);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        if (handler instanceof HandlerMethod hm) {
            RequirePerm rp = hm.getMethodAnnotation(RequirePerm.class);
            if (rp == null) {
                rp = hm.getBeanType().getAnnotation(RequirePerm.class);
            }
            if (rp != null) {
                permissionService.require(rp.value());
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Ctx.clear();
    }
}
