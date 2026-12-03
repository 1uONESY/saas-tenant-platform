package com.luonesy.saas.interceptor;

import com.luonesy.saas.tenant.TenantContext;
import com.luonesy.saas.util.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 从 Authorization: Bearer <jwt> 解析租户，写入 TenantContext。
 * 请求结束在 afterCompletion 清理，防止线程复用串租户。
 */
@Component
public class TenantInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    public TenantInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        // 上一个请求万一没清干净，先兜底清一次
        TenantContext.clear();

        // 跨域预检直接放行，否则浏览器 OPTIONS 会被 401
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
            if (tenantId == null) {
                writeUnauthorized(response, "token 中缺少 tenantId");
                return false;
            }
            TenantContext.setTenantId(tenantId);
            request.setAttribute("userId", jwtUtil.getUserId(claims));
            request.setAttribute("username", claims.get("username"));
            return true;
        } catch (Exception e) {
            // 签名不匹配、过期、格式错误都走这里
            writeUnauthorized(response, "token 无效或已过期");
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
