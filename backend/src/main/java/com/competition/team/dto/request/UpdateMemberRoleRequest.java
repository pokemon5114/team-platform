package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;

/** 设置团队成员角色 */
public record UpdateMemberRoleRequest(
        @NotBlank(message = "角色不能为空") String role) {
}
