package com.luonesy.saas.dto;

/**
 * 登录入参。username 在租户内唯一，所以必须同时指定租户。
 */
public record LoginRequest(String tenantCode, String username, String password) {
}
