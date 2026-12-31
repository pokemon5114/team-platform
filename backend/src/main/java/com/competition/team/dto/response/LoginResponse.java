package com.competition.team.dto.response;

/** 登录响应 */
public record LoginResponse(String token, UserResponse user) {
}
