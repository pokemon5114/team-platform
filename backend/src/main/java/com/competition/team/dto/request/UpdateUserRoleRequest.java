package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;

/** 管理员调整账号角色请求 */
public record UpdateUserRoleRequest(@NotBlank(message = "角色不能为空") String role) {
}
