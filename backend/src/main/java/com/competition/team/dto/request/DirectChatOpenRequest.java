package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 发起私聊 */
public record DirectChatOpenRequest(
        @NotNull(message = "对方用户ID不能为空") Long peerId,
        /** 来源场景:TEACHER / ADMIN / TEAM / RECRUITMENT / OTHER */
        String scope) {
}
