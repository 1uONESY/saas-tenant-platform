package com.luonesy.saas.config;

import com.luonesy.saas.interceptor.PermissionInterceptor;
import com.luonesy.saas.interceptor.TenantInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final TenantInterceptor tenantInterceptor;
    private final PermissionInterceptor permissionInterceptor;

    public WebMvcConfig(TenantInterceptor tenantInterceptor, PermissionInterceptor permissionInterceptor) {
        this.tenantInterceptor = tenantInterceptor;
        this.permissionInterceptor = permissionInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 静态资源不参与鉴权，否则测试页面自己打不开
        String[] exclude = {"/auth/login", "/error", "/", "/index.html", "/favicon.ico"};

        // 顺序很重要：先解析身份和租户，再校验权限
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(exclude)
                .order(1);

        registry.addInterceptor(permissionInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(exclude)
                .order(2);
    }
}
