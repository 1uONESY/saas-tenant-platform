package com.luonesy.saas.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.luonesy.saas.tenant.TenantContext;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

@Configuration
public class MybatisPlusConfig {

    /** 没有 tenant_id 列、不参与租户隔离的表 */
    private static final Set<String> IGNORE_TABLES = Set.of(
            "sys_tenant",
            "sys_menu",
            "sys_user_role",
            "sys_role_menu"
    );

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {

            @Override
            public Expression getTenantId() {
                Long tenantId = TenantContext.getTenantId();
                // 兜底：没设置租户时用 0，避免 NPE
                return new LongValue(tenantId == null ? 0L : tenantId);
            }

            @Override
            public String getTenantIdColumn() {
                return "tenant_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                // 无 tenant_id 列的表必须排除，否则插件拼 tenant_id 直接 SQL 报错
                return IGNORE_TABLES.contains(tableName.toLowerCase());
            }
        }));
        return interceptor;
    }
}
