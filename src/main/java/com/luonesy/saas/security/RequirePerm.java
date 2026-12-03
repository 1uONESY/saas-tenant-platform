package com.luonesy.saas.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口需要的权限点，等价于 Spring Security 的 @PreAuthorize("hasAuthority('xxx')")。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePerm {

    /** 权限标识，如 user:add */
    String value();
}
