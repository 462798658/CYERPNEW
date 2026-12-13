package com.chainpos.security;

import com.chainpos.common.Ctx;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class JwtUtil {
    private final SecretKey key;
    private final long expireHours;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.expire-hours:12}") long expireHours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireHours = expireHours;
    }

    public String create(Ctx.LoginUser u) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tenantId", u.getTenantId());
        claims.put("storeId", u.getStoreId());
        claims.put("name", u.getUserName());
        claims.put("tenantName", u.getTenantName());
        claims.put("platform", u.isPlatformAdmin());
        claims.put("scope", u.getDataScope());
        claims.put("stores", u.getStoreIds());
        claims.put("client", u.getClientType());
        claims.put("roleId", u.getRoleId());
        claims.put("roleCode", u.getRoleCode());
        return Jwts.builder()
                .subject(String.valueOf(u.getUserId()))
                .claims(claims)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plus(Duration.ofHours(expireHours))))
                .signWith(key)
                .compact();
    }

    @SuppressWarnings("unchecked")
    public Ctx.LoginUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        Ctx.LoginUser u = new Ctx.LoginUser();
        u.setUserId(Long.valueOf(c.getSubject()));
        u.setTenantId(asLong(c.get("tenantId")));
        u.setStoreId(asLong(c.get("storeId")));
        u.setUserName((String) c.get("name"));
        u.setTenantName((String) c.get("tenantName"));
        u.setPlatformAdmin(Boolean.TRUE.equals(c.get("platform")));
        u.setDataScope(c.get("scope") == null ? 5 : ((Number) c.get("scope")).intValue());
        Object stores = c.get("stores");
        if (stores instanceof List<?> list) {
            u.setStoreIds(list.stream().map(x -> ((Number) x).longValue()).toList());
        }
        u.setClientType(c.get("client") == null ? 2 : ((Number) c.get("client")).intValue());
        u.setRoleId(asLong(c.get("roleId")));
        u.setRoleCode((String) c.get("roleCode"));
        return u;
    }

    private Long asLong(Object v) {
        return v == null ? 0L : ((Number) v).longValue();
    }
}
