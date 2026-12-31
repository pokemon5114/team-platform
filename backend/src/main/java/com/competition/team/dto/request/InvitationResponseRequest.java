package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 响应邀请请求 */
public record InvitationResponseRequest(
        @NotNull(message = "响应结果不能为空") Boolean accept) {
}
