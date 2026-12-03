package com.luonesy.saas.dto;

public record LoginResponse(String token, Long userId, Long tenantId, String username) {
}
