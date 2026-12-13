package com.chainpos.common;

import java.util.ArrayList;
import java.util.List;

public final class Ctx {
    public static class LoginUser {
        private Long userId;
        private Long tenantId;
        private Long storeId;
        private List<Long> storeIds = new ArrayList<>();
        private boolean platformAdmin;
        private int dataScope = 5;
        private int clientType = 1;
        private String userName = "";
        private String tenantName = "";
        private String roleCode = "";

        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Long getTenantId() { return tenantId; }
        public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
        public Long getStoreId() { return storeId; }
        public void setStoreId(Long storeId) { this.storeId = storeId; }
        public List<Long> getStoreIds() { return storeIds; }
        public void setStoreIds(List<Long> storeIds) { this.storeIds = storeIds == null ? new ArrayList<>() : storeIds; }
        public boolean isPlatformAdmin() { return platformAdmin; }
        public void setPlatformAdmin(boolean platformAdmin) { this.platformAdmin = platformAdmin; }
        public int getDataScope() { return dataScope; }
        public void setDataScope(int dataScope) { this.dataScope = dataScope; }
        public int getClientType() { return clientType; }
        public void setClientType(int clientType) { this.clientType = clientType; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public String getTenantName() { return tenantName; }
        public void setTenantName(String tenantName) { this.tenantName = tenantName; }
        public String getRoleCode() { return roleCode; }
        public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
        public boolean isStoreScoped() { return dataScope >= 4; }
    }

    private static final ThreadLocal<LoginUser> TL = new ThreadLocal<>();

    public static void set(LoginUser user) { TL.set(user); }
    public static LoginUser user() { return TL.get(); }
    public static void clear() { TL.remove(); }

    public static Long userId() { return user() == null ? 0L : user().getUserId(); }
    public static Long tenantId() { return user() == null ? 0L : user().getTenantId(); }
    public static String userName() { return user() == null ? "" : user().getUserName(); }
    public static boolean isPlatform() { return user() != null && user().isPlatformAdmin(); }
    public static Long currentStoreId() {
        LoginUser u = user();
        if (u == null) return 0L;
        return u.getStoreId() == null ? 0L : u.getStoreId();
    }
    public static boolean hasStore(Long storeId) {
        LoginUser u = user();
        if (u == null) return false;
        if (u.isPlatformAdmin()) return true;
        return u.getStoreIds() != null && u.getStoreIds().contains(storeId);
    }
}
