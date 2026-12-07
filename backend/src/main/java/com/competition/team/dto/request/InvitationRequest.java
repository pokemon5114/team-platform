package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 发送入队邀请请求 */
public record InvitationRequest(
        @NotNull(message = "团队ID不能为空") Long teamId,
        @NotNull(message = "被邀请用户ID不能为空") Long userId,
        Long recruitmentId,
        @Size(max = 500, message = "邀请消息不能超过500字") String message) {
}
