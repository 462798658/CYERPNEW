package com.chainpos.common;

import lombok.Data;

import java.util.List;

/**
 * 请求级上下文：租户与登录用户。所有租户与数据范围判断均以此为准，禁止从请求参数取 tenant_id。
 */
public class Ctx {
    @Data
    public static class LoginUser {
        private Long userId;
        private Long tenantId;
        private Long storeId;
        private String userName;
        private String tenantName;
        private boolean platformAdmin;
        /** 1 平台 2 租户 3 区域 4 指定门店 5 本店 */
        private int dataScope;
        private List<Long> storeIds;
        private int clientType;
        private Long roleId;
        private String roleCode;
    }

    private static final ThreadLocal<LoginUser> USER = new ThreadLocal<>();
    private static final ThreadLocal<Long> SELECTED_STORE = new ThreadLocal<>();

    public static void set(LoginUser u) {
        USER.set(u);
    }

    public static LoginUser user() {
        return USER.get();
    }

    public static void clear() {
        USER.remove();
        SELECTED_STORE.remove();
    }

    public static void setSelectedStore(Long storeId) {
        SELECTED_STORE.set(storeId);
    }

    public static Long tenantId() {
        LoginUser u = USER.get();
        return u == null ? null : u.getTenantId();
    }

    public static Long userId() {
        LoginUser u = USER.get();
        return u == null ? 0L : u.getUserId();
    }

    public static String userName() {
        LoginUser u = USER.get();
        return u == null ? "" : u.getUserName();
    }

    /** 当前请求实际查看的门店：优先请求头选择的门店，其次登录默认门店 */
    public static Long currentStoreId() {
        Long sel = SELECTED_STORE.get();
        if (sel != null && sel > 0) {
            return sel;
        }
        LoginUser u = USER.get();
        return u == null ? 0L : (u.getStoreId() == null ? 0L : u.getStoreId());
    }

    public static boolean isPlatform() {
        LoginUser u = USER.get();
        return u != null && u.isPlatformAdmin();
    }

    public static boolean isStoreScoped() {
        LoginUser u = USER.get();
        if (u == null || u.isPlatformAdmin()) {
            return false;
        }
        return u.getDataScope() >= 4;
    }

    public static boolean hasStore(Long storeId) {
        LoginUser u = USER.get();
        if (u == null || u.isPlatformAdmin()) {
            return true;
        }
        if (u.getDataScope() <= 2) {
            return true;
        }
        return u.getStoreIds() != null && u.getStoreIds().contains(storeId);
    }
}
