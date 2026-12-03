package com.luonesy.saas.interceptor;

import com.luonesy.saas.security.ApiException;
import com.luonesy.saas.security.LoginUser;
import com.luonesy.saas.security.LoginUserHolder;
import com.luonesy.saas.service.PermissionService;
import com.luonesy.saas.tenant.TenantContext;
import com.luonesy.saas.util.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 解析 JWT -> 设置租户上下文 -> 加载权限快照。
 * 请求结束统一清理两个 ThreadLocal。
 */
@Component
public class TenantInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final PermissionService permissionService;

    public TenantInterceptor(JwtUtil jwtUtil, PermissionService permissionService) {
        this.jwtUtil = jwtUtil;
        this.permissionService = permissionService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        // 兜底：上一个请求异常中断可能残留
        clearContext();

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            writeUnauthorized(response, "缺少 Authorization: Bearer <token>");
            return false;
        }

        try {
            Claims claims = jwtUtil.parse(auth.substring(7));
            Long tenantId = jwtUtil.getTenantId(claims);
            Long userId = jwtUtil.getUserId(claims);
            if (tenantId == null || userId == null) {
                writeUnauthorized(response, "token 信息不完整");
                return false;
            }

            // 顺序不能反：先设租户，后面查角色/菜单才会被租户插件过滤
            TenantContext.setTenantId(tenantId);

            LoginUser loginUser = permissionService.load(userId, tenantId);
            if (loginUser == null) {
                clearContext();
                writeUnauthorized(response, "用户不存在");
                return false;
            }
            LoginUserHolder.set(loginUser);
            request.setAttribute("userId", userId);
            request.setAttribute("username", loginUser.getUsername());
            return true;
        } catch (ApiException e) {
            clearContext();
            writeUnauthorized(response, e.getMessage());
            return false;
        } catch (Exception e) {
            clearContext();
            writeUnauthorized(response, "token 无效或已过期");
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        clearContext();
    }

    private void clearContext() {
        TenantContext.clear();
        LoginUserHolder.clear();
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
