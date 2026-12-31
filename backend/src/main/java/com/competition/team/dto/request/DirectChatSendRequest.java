package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 私聊发言 */
public record DirectChatSendRequest(
        @NotBlank(message = "消息内容不能为空") @Size(max = 1000, message = "消息最多1000字") String content) {
}
