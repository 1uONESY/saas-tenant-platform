package com.luonesy.saas.security;

import lombok.Data;

import java.util.Set;

/**
 * 当前请求的登录用户快照。由拦截器每次请求从库里加载。
 */
@Data
public class LoginUser {

    private Long userId;

    private Long tenantId;

    private Long deptId;

    private String username;

    /** 权限点集合，如 user:list / user:add */
    private Set<String> perms;

    /** 多个角色时取最宽的范围（数值最小） */
    private int dataScope;
}
