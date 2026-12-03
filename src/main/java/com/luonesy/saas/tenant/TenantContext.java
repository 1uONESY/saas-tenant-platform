package com.luonesy.saas.tenant;

public class TenantContext {

    private static final ThreadLocal<Long> HOLDER = new ThreadLocal<>();

    public static void setTenantId(Long id) {
        HOLDER.set(id);
    }

    public static Long getTenantId() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
