package com.chainpos.security;

import com.chainpos.common.Ctx;
import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.ArrayList;
import java.util.List;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtUtil jwtUtil;
    private final PermissionService permissions;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(JwtUtil jwtUtil, PermissionService permissions, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.permissions = permissions;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        if (!(handler instanceof HandlerMethod method)) return true;

        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return reject(response, 401, "未登录或登录已过期");
        }
        try {
            Claims claims = jwtUtil.parse(auth.substring(7));
            Ctx.LoginUser user = new Ctx.LoginUser();
            user.setUserId(Long.valueOf(claims.getSubject()));
            user.setTenantId(SqlUtil.longOf(claims.get("tenantId")));
            user.setStoreId(SqlUtil.longOf(claims.get("storeId")));
            List<?> stores = claims.get("storeIds", List.class);
            List<Long> ids = new ArrayList<>();
            if (stores != null) {
                for (Object s : stores) ids.add(SqlUtil.longOf(s));
            }
            user.setStoreIds(ids);
            user.setPlatformAdmin(Boolean.TRUE.equals(claims.get("platform")));
            user.setDataScope(SqlUtil.intOf(claims.get("scope"), 5));
            user.setClientType(SqlUtil.intOf(claims.get("client"), 1));
            user.setUserName(SqlUtil.str(claims.get("name")));
            user.setTenantName(SqlUtil.str(claims.get("tenantName")));
            user.setRoleCode(SqlUtil.str(claims.get("roleCode")));

            String headerStore = request.getHeader("X-Store-Id");
            if (headerStore != null && !headerStore.isBlank()) {
                long sid = SqlUtil.longOf(headerStore);
                if (sid > 0 && (user.isPlatformAdmin() || ids.contains(sid))) {
                    user.setStoreId(sid);
                }
            }
            Ctx.set(user);

            RequirePerm perm = method.getMethodAnnotation(RequirePerm.class);
            if (perm == null) perm = method.getBeanType().getAnnotation(RequirePerm.class);
            if (perm != null && !permissions.has(perm.value())) {
                return reject(response, 403, "无权限：" + perm.value());
            }
            return true;
        } catch (Exception e) {
            return reject(response, 401, "登录已失效，请重新登录");
        }
    }

    private boolean reject(HttpServletResponse response, int code, String message) throws Exception {
        response.setStatus(200);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Ctx.clear();
    }
}
