package com.luonesy.saas.interceptor;

import com.luonesy.saas.security.ApiException;
import com.luonesy.saas.security.LoginUser;
import com.luonesy.saas.security.LoginUserHolder;
import com.luonesy.saas.security.RequirePerm;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 方法级权限校验：读取 @RequirePerm，比对当前用户权限点。
 * 必须注册在 TenantInterceptor 之后，否则 LoginUser 还没加载。
 */
@Component
public class PermissionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequirePerm requirePerm = handlerMethod.getMethodAnnotation(RequirePerm.class);
        if (requirePerm == null) {
            requirePerm = handlerMethod.getBeanType().getAnnotation(RequirePerm.class);
        }
        if (requirePerm == null) {
            return true;
        }

        LoginUser current = LoginUserHolder.get();
        if (current == null) {
            throw ApiException.unauthorized("未登录");
        }
        if (current.getPerms() == null || !current.getPerms().contains(requirePerm.value())) {
            throw ApiException.forbidden("无权限：" + requirePerm.value());
        }
        return true;
    }
}
