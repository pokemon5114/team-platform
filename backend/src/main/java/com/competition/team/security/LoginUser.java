package com.competition.team.security;

/**
 * 登录用户载体(存于 SecurityContext)
 */
public record LoginUser(Long userId, String username, String role) {
}
